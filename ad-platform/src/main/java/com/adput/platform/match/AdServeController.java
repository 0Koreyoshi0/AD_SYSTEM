package com.adput.platform.match;

import com.adput.common.api.ApiResult;
import com.adput.common.dto.AdServeItem;
import com.adput.common.dto.AdServeResponse;
import com.adput.common.dto.InterestTagDto;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.interest.InterestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private final AdRequestLogMapper adRequestLogMapper;

    public AdServeController(RecallService recallService, FallbackService fallbackService,
                             InterestService interestService, AdMapper adMapper,
                             AdRequestLogMapper adRequestLogMapper) {
        this.recallService = recallService;
        this.fallbackService = fallbackService;
        this.interestService = interestService;
        this.adMapper = adMapper;
        this.adRequestLogMapper = adRequestLogMapper;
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

        List<AdCandidate> candidates = recallService.recall(slotCode, uid, now, region, hourOfDay);
        List<InterestTag> tags = tagsOf(uid);
        List<ScoredAd> scored = MatchService.rank(candidates, tags, topN);

        boolean fallback = scored.isEmpty();
        List<AdServeItem> items = fallback
                ? fallbackService.pick(topN)
                : loadItems(scored);

        writeLog(requestId, slotCode, uid, candidates.size(), items, (int) (System.currentTimeMillis() - start));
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

    private void writeLog(String requestId, String slotCode, String uid, int candidateCnt,
                          List<AdServeItem> items, int costMs) {
        try {
            AdRequestLog log = new AdRequestLog();
            log.setRequestId(requestId);
            log.setSlotCode(slotCode);
            log.setUid(uid);
            log.setCandidateCnt(candidateCnt);
            log.setReturnedIds(items.stream().map(i -> String.valueOf(i.adId())).collect(Collectors.joining(",")));
            log.setCostMs(costMs);
            adRequestLogMapper.insert(log);
        } catch (RuntimeException e) {
            AdServeController.log.warn("投放日志写入失败（不影响投放）：{}", e.toString());
        }
    }
}
