package com.adput.platform.match;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.AdServeItem;
import com.adput.common.dto.AdServeResponse;
import com.adput.common.dto.InterestTagDto;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.interest.InterestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * API-09：媒体站取广告。签名由 {@code SignatureInterceptor} 校验。
 */
@RestController
@RequestMapping("/openapi/ad")
public class AdServeController {

    private static final Logger log = LoggerFactory.getLogger(AdServeController.class);

    private final RecallService recallService;
    private final FallbackService fallbackService;
    private final InterestService interestService;
    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;
    private final AdRequestLogMapper adRequestLogMapper;
    private final double minMatch;

    public AdServeController(RecallService recallService, FallbackService fallbackService,
                             InterestService interestService, AdMapper adMapper,
                             AdSlotMapper adSlotMapper, AdRequestLogMapper adRequestLogMapper,
                             @Value("${adput.platform.min-match:0.3}") double minMatch) {
        this.recallService = recallService;
        this.fallbackService = fallbackService;
        this.interestService = interestService;
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
        this.adRequestLogMapper = adRequestLogMapper;
        this.minMatch = minMatch;
    }

    @GetMapping("/serve")
    public ApiResult<AdServeResponse> serve(@RequestParam String slotCode,
                                            @RequestParam(required = false) String siteCode,
                                            @RequestParam(required = false) String uid,
                                            @RequestParam(required = false) String region,
                                            @RequestParam(required = false) Integer hour,
                                            @RequestParam(defaultValue = "3") int topN) {
        long start = System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        int hourOfDay = hour == null ? now.getHour() : hour;
        String code = slotCode == null ? "" : slotCode.trim().toLowerCase();

        AdSlot slot = adSlotMapper.selectBySlotCode(code);
        if (slot == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告位未注册：" + slotCode);
        }
        // v1.1：返回条数由广告位容量决定，媒体传的 topN 一律向下收敛
        int capacity = slot.getCapacity() == null || slot.getCapacity() <= 0 ? 1 : slot.getCapacity();
        int limit = Math.min(Math.max(topN, 1), capacity);
        if (slot.getStatus() != null && slot.getStatus() == 0) {
            // 位已关闭：不投任何广告，也不做兜底替换，由媒体站渲染占位素材
            writeLog(requestId, code, uid, 0, 0, List.of(), "广告位已关闭", (int) (System.currentTimeMillis() - start));
            return ApiResult.ok(new AdServeResponse(requestId, true, List.of()));
        }

        List<AdCandidate> candidates = recallService.recall(code, uid, now, region, hourOfDay);
        List<InterestTag> tags = tagsOf(uid);
        // v1.1：相关性是门槛而不是排序项——低于 min-match 的广告不参投，出价再高也买不到曝光
        List<AdCandidate> invited = candidates.stream()
                .filter(candidate -> MatchService.relevance(candidate, tags) >= minMatch)
                .toList();
        List<ScoredAd> scored = MatchService.rank(invited, tags, limit);

        boolean fallback = scored.isEmpty();
        List<AdServeItem> items = fallback
                ? fallbackService.pick(code, limit)
                : loadItems(scored);
        String reason = fallback
                ? (candidates.isEmpty() ? "无候选广告（未配置本位或排期/地域/时段不命中）"
                : items.isEmpty() ? "广告池为空，无法兜底" : "相关性未达门槛，走兜底")
                : null;

        writeLog(requestId, code, uid, candidates.size(), invited.size(), items, reason,
                (int) (System.currentTimeMillis() - start));
        return ApiResult.ok(new AdServeResponse(requestId, fallback, items));
    }

    private List<AdServeItem> loadItems(List<ScoredAd> scored) {
        List<AdServeItem> items = new ArrayList<>(scored.size());
        for (ScoredAd item : scored) {
            Ad ad = adMapper.selectById(item.adId());
            if (ad == null) {
                continue;
            }
            items.add(new AdServeItem(ad.getId(), ad.getTitle(), ad.getCreativeUrl(), ad.getLandingUrl()));
        }
        return items;
    }

    /** 无 UID 或档案不存在都按「无兴趣」处理，不影响出广告。 */
    private List<InterestTag> tagsOf(String uid) {
        if (uid == null || uid.isBlank()) {
            return List.of();
        }
        try {
            return interestService.tagsOf(uid).tags().stream()
                    .map(tag -> new InterestTag(tag.tagType(), tag.tagValue(), tag.weight()))
                    .collect(Collectors.toList());
        } catch (BizException e) {
            return List.of();
        }
    }

    private void writeLog(String requestId, String slotCode, String uid, int candidateCnt, int invitedCnt,
                          List<AdServeItem> items, String rejectReason, int costMs) {
        try {
            AdRequestLog log = new AdRequestLog();
            log.setRequestId(requestId);
            log.setSlotCode(slotCode);
            log.setUid(uid);
            log.setCandidateCnt(candidateCnt);
            log.setInvitedCnt(invitedCnt);
            log.setDecidedCnt(invitedCnt);
            log.setReturnedCnt(items.size());
            log.setRejectReason(rejectReason);
            log.setReturnedIds(items.stream().map(i -> String.valueOf(i.adId())).collect(Collectors.joining(",")));
            log.setCostMs(costMs);
            adRequestLogMapper.insert(log);
        } catch (RuntimeException e) {
            AdServeController.log.warn("投放日志写入失败（不影响投放）：{}", e.toString());
        }
    }
}
