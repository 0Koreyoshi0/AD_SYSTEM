package com.adput.platform.billing;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 预算扣减并发安全（Review Focus #3：100 线程不能把余额扣成负数）。 */
@Tag("db")
@SpringBootTest
class BudgetConcurrencyTest extends AdDbTestSupport {

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private AdMapper adMapper;

    @Autowired
    private AdStateService adStateService;

    private long createAd(String budget) {
        Ad ad = new Ad();
        ad.setMemberId(2L);
        ad.setAdvertiserId(2L);
        ad.setTitle("预算测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/budget/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("12.50"));
        ad.setBudgetTotal(new BigDecimal(budget));
        ad.setBudgetRemaining(new BigDecimal(budget));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(1));
        ad.setTargetJson("{}");
        ad.setStatus("ONLINE");
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad.getId();
    }

    private BigDecimal remaining(long adId) {
        return adMapper.selectById(adId).getBudgetRemaining();
    }

    @Test
    void deduct_余额充足_扣减并返回true() {
        long adId = createAd("10.00");
        assertTrue(budgetService.deduct(adId, new BigDecimal("1.0000"), "EXPOSE", null));
        assertEquals(0, new BigDecimal("9.0000").compareTo(remaining(adId)));
    }

    @Test
    void deduct_余额不足_返回false且余额不变() {
        long adId = createAd("0.50");
        assertFalse(budgetService.deduct(adId, new BigDecimal("1.0000"), "EXPOSE", null));
        assertEquals(0, new BigDecimal("0.50").compareTo(remaining(adId)), "拒绝扣费时余额不能动");
        assertEquals("EXHAUSTED", adMapper.selectById(adId).getStatus(), "余额不够就下线，别继续投");
    }

    @Test
    void deduct_100并发扣减_余额不为负() throws InterruptedException {
        long adId = createAd("1.00");
        int threads = 100;
        BigDecimal each = new BigDecimal("0.0500");
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger success = new AtomicInteger();
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    if (budgetService.deduct(adId, each, "EXPOSE", null)) {
                        success.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertEquals(20, success.get(), "1.00 / 0.05 只应成功 20 次");
        assertTrue(remaining(adId).signum() >= 0, "余额绝不能为负");
        assertEquals(0, BigDecimal.ZERO.compareTo(remaining(adId)));
    }

    @Test
    void deduct_千次一分_无精度丢失() {
        long adId = createAd("0.1000");
        int success = 0;
        for (int i = 0; i < 1000; i++) {
            if (budgetService.deduct(adId, new BigDecimal("0.0001"), "EXPOSE", null)) {
                success++;
            }
        }
        assertEquals(1000, success, "0.0001 × 1000 应恰好扣完");
        assertEquals(0, BigDecimal.ZERO.compareTo(remaining(adId)), "DECIMAL 扣减不能留下 0.0001 的尾巴");
    }

    @Test
    void deduct_余额扣到0_广告转EXHAUSTED() {
        long adId = createAd("0.05");
        assertTrue(budgetService.deduct(adId, new BigDecimal("0.0500"), "EXPOSE", null));
        assertEquals("EXHAUSTED", adMapper.selectById(adId).getStatus());
    }

    @Test
    void markExpired_重复调用_幂等() {
        long adId = createAd("5.00");
        assertTrue(adStateService.markExpired(adId));
        assertFalse(adStateService.markExpired(adId), "已经是 EXPIRED 就不该再改一次");
        assertEquals("EXPIRED", adMapper.selectById(adId).getStatus());
    }
}
