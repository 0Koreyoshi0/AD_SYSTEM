package com.adput.platform.report;

import com.adput.common.api.ApiResult;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** API-11 / API-12：广告效果统计与媒体日结单（签名由拦截器校验）。 */
@RestController
@RequestMapping("/openapi")
public class StatController {

    private final StatService statService;

    public StatController(StatService statService) {
        this.statService = statService;
    }

    @GetMapping("/stat/ad/{adId}")
    public ApiResult<StatViews.AdStatView> adStat(
            @PathVariable long adId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResult.ok(statService.adStat(adId, from, to));
    }

    @GetMapping("/settlement/daily")
    public ApiResult<StatViews.SettlementView> settlement(
            @RequestParam String siteCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResult.ok(statService.settlement(siteCode, from, to));
    }
}
