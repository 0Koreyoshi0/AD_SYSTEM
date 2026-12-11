package com.adput.news.revenue;

import com.adput.common.api.ApiResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 媒体收益看板：透传平台日结单。
 * 平台不可达时返回缓存并标 stale=true，前端据此提示「数据可能延迟」。
 */
@RestController
@RequestMapping("/api/publisher")
public class RevenueController {

    private static final Logger log = LoggerFactory.getLogger(RevenueController.class);

    private final PlatformSettlementClient settlementClient;
    private final Map<String, RevenueView> cache = new ConcurrentHashMap<>();

    public RevenueController(PlatformSettlementClient settlementClient) {
        this.settlementClient = settlementClient;
    }

    @GetMapping("/revenue")
    public ApiResult<RevenueView> revenue(@RequestParam(required = false) String from,
                                          @RequestParam(required = false) String to) {
        String key = (from == null ? "" : from) + "|" + (to == null ? "" : to);
        try {
            RevenueView view = settlementClient.settlement(from, to);
            cache.put(key, view);
            return ApiResult.ok(view);
        } catch (RuntimeException e) {
            log.warn("平台日结接口不可用，返回缓存：{}", e.toString());
            RevenueView cached = cache.get(key);
            if (cached == null) {
                return ApiResult.ok(new RevenueView(BigDecimal.ZERO, List.of(), true));
            }
            return ApiResult.ok(new RevenueView(cached.total(), cached.records(), true));
        }
    }
}
