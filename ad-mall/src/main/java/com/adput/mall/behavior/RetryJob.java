package com.adput.mall.behavior;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** 兜底重试：每分钟扫一次未上报的浏览日志，最多重试 5 次。 */
@Component
public class RetryJob {

    private static final Logger log = LoggerFactory.getLogger(RetryJob.class);
    private static final int MAX_RETRY = 5;

    private final BrowseLogMapper browseLogMapper;
    private final BehaviorReporter behaviorReporter;

    public RetryJob(BrowseLogMapper browseLogMapper, BehaviorReporter behaviorReporter) {
        this.browseLogMapper = browseLogMapper;
        this.behaviorReporter = behaviorReporter;
    }

    @Scheduled(fixedDelay = 60_000L)
    public void scheduledRetry() {
        int retried = runOnce();
        if (retried > 0) {
            log.info("浏览行为重试完成：{} 条", retried);
        }
    }

    /** 抽出来便于测试直接调用。 */
    public int runOnce() {
        List<BrowseLog> due = browseLogMapper.selectDueForRetry();
        int retried = 0;
        for (BrowseLog browseLog : due) {
            int retryCount = browseLog.getRetryCount() == null ? 0 : browseLog.getRetryCount();
            if (retryCount >= MAX_RETRY) {
                browseLogMapper.markAbandoned(browseLog.getId());
                log.warn("浏览行为上报放弃：id={}", browseLog.getId());
                continue;
            }
            behaviorReporter.report(browseLog, null);
            retried++;
        }
        return retried;
    }
}
