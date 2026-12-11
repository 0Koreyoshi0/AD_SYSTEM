package com.adput.mall.behavior;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 行为上报器：失败只累计 retry_count，绝不抛出到业务线程（详情页不能被平台拖慢）。
 */
@Service
public class BehaviorReporter {

    private static final Logger log = LoggerFactory.getLogger(BehaviorReporter.class);

    private final MallBehaviorClient behaviorClient;
    private final BrowseLogMapper browseLogMapper;
    private final AtomicLong successTotal = new AtomicLong();
    private final AtomicLong failTotal = new AtomicLong();

    public BehaviorReporter(MallBehaviorClient behaviorClient, BrowseLogMapper browseLogMapper) {
        this.behaviorClient = behaviorClient;
        this.browseLogMapper = browseLogMapper;
    }

    @Async("browseReportExecutor")
    public void reportAsync(BrowseLog browseLog, String categoryName) {
        report(browseLog, categoryName);
    }

    public void report(BrowseLog browseLog, String categoryName) {
        try {
            behaviorClient.report(browseLog, categoryName);
            browseLogMapper.markReported(browseLog.getId());
            successTotal.incrementAndGet();
        } catch (RuntimeException e) {
            failTotal.incrementAndGet();
            browseLogMapper.incrementRetry(browseLog.getId());
            log.warn("行为上报失败，等待重试：id={}, cause={}", browseLog.getId(), e.toString());
        }
    }

    public long successTotal() {
        return successTotal.get();
    }

    public long failTotal() {
        return failTotal.get();
    }
}
