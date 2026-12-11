package com.adput.platform.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 每分钟收一次过期广告。
 *
 * <p>没有这个兜底，广告会在排期结束后继续被召回——因为召回只查 ONLINE，
 * 没人主动改状态它就永远是 ONLINE。</p>
 */
@Component
public class AdStateJob {

    private static final Logger log = LoggerFactory.getLogger(AdStateJob.class);

    private final AdStateService adStateService;

    public AdStateJob(AdStateService adStateService) {
        this.adStateService = adStateService;
    }

    @Scheduled(fixedDelayString = "${adput.platform.expire-job-delay-millis:60000}", initialDelay = 10000)
    public void expireOutdatedAds() {
        int count = adStateService.expireOutdated(LocalDateTime.now());
        if (count > 0) {
            log.info("排期结束自动下线：{} 条广告置为 EXPIRED", count);
        }
    }
}
