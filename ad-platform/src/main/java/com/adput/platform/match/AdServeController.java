package com.adput.platform.match;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.AdServeItem;
import com.adput.common.dto.AdServeResponse;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.AdSlotAssignmentService;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.AdSlot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * API-09：媒体站取广告。签名由 {@code SignatureInterceptor} 校验。
 *
 * <p>选品与现场分配在 {@link AdServeService}；本类只做「位校验 → 释放失效占位 → 决策 → 写请求日志」。</p>
 */
@RestController
@RequestMapping("/openapi/ad")
public class AdServeController {

    private static final Logger log = LoggerFactory.getLogger(AdServeController.class);

    private final AdServeService adServeService;
    private final AdSlotAssignmentService assignmentService;
    private final AdSlotMapper adSlotMapper;
    private final AdRequestLogMapper adRequestLogMapper;

    public AdServeController(AdServeService adServeService, AdSlotAssignmentService assignmentService,
                             AdSlotMapper adSlotMapper, AdRequestLogMapper adRequestLogMapper) {
        this.adServeService = adServeService;
        this.assignmentService = assignmentService;
        this.adSlotMapper = adSlotMapper;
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
        String code = slotCode == null ? "" : slotCode.trim().toLowerCase();

        AdSlot slot = adSlotMapper.selectBySlotCode(code);
        if (slot == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告位未注册：" + slotCode);
        }
        // 先把失效占位释放掉：广告下线/驳回/预算耗尽/过期、位被禁用都要立刻让出空位
        assignmentService.releaseInvalid(now);
        assignmentService.releaseExpired(now);

        // v1.1：返回条数由广告位容量决定，媒体传的 topN 一律向下收敛
        int capacity = slot.getCapacity() == null || slot.getCapacity() <= 0 ? 1 : slot.getCapacity();
        int limit = Math.min(Math.max(topN, 1), capacity);
        if (slot.getStatus() != null && slot.getStatus() == 0) {
            // 位已关闭：不投任何广告，也不做兜底替换，由媒体站渲染占位素材
            writeLog(requestId, code, uid, 0, 0, List.of(), "广告位已关闭",
                    (int) (System.currentTimeMillis() - start));
            return ApiResult.ok(new AdServeResponse(requestId, true, List.of()));
        }

        AdServeService.Decision decision = adServeService.decide(slot, code, uid, region, hourOfDay, limit);
        int costMs = (int) (System.currentTimeMillis() - start);
        writeLog(requestId, code, uid, decision.candidateCnt(), decision.invitedCnt(),
                decision.items(), decision.reason(), costMs);
        log.info("投放决策 site={} slot={} uid={} returned={} fallback={} reason={} costMs={} requestId={}",
                siteCode, code, uid, decision.items().size(), decision.fallback(), decision.reason(),
                costMs, requestId);
        return ApiResult.ok(new AdServeResponse(requestId, decision.fallback(), decision.items()));
    }

    private void writeLog(String requestId, String slotCode, String uid, int candidateCnt, int invitedCnt,
                          List<AdServeItem> items, String rejectReason, int costMs) {
        try {
            AdRequestLog row = new AdRequestLog();
            row.setRequestId(requestId);
            row.setSlotCode(slotCode);
            row.setUid(uid);
            row.setCandidateCnt(candidateCnt);
            row.setInvitedCnt(invitedCnt);
            row.setDecidedCnt(invitedCnt);
            row.setReturnedCnt(items.size());
            row.setRejectReason(rejectReason);
            row.setReturnedIds(items.stream().map(i -> String.valueOf(i.adId())).collect(Collectors.joining(",")));
            row.setCostMs(costMs);
            adRequestLogMapper.insert(row);
        } catch (RuntimeException e) {
            log.warn("投放日志写入失败（不影响投放）：{}", e.toString());
        }
    }
}
