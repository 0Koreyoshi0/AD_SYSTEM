package com.adput.platform.report;

import com.adput.platform.billing.AdEventMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** 每天 00:05 结算前一天。补跑：直接调 {@code StatService.runFor(date)} 即可。 */
@Component
public class SettlementJob {

    private static final Logger log = LoggerFactory.getLogger(SettlementJob.class);

    private final StatService statService;

    public SettlementJob(StatService statService) {
        this.statService = statService;
    }

    @Scheduled(cron = "${adput.platform.settlement-cron:0 5 0 * * ?}")
    public void runDaily() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        int ads = statService.runFor(yesterday);
        log.info("日结完成：{} 共 {} 条广告，媒体日结单已更新", yesterday, ads);
    }
}
