package com.adput.platform.billing;

import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 预算扣减：一条 SQL 同时完成「判断余额够不够」和「扣减」，天然并发安全，不需要分布式锁。
 *
 * <p>扣减成功同事务写 budget_ledger；余额扣到 0 立即把广告置 EXHAUSTED。</p>
 */
@Service
public class BudgetService {

    private static final Logger log = LoggerFactory.getLogger(BudgetService.class);

    private final AdMapper adMapper;
    private final BudgetLedgerMapper ledgerMapper;
    private final AdStateService adStateService;

    public BudgetService(AdMapper adMapper, BudgetLedgerMapper ledgerMapper, AdStateService adStateService) {
        this.adMapper = adMapper;
        this.ledgerMapper = ledgerMapper;
        this.adStateService = adStateService;
    }

    @Transactional
    public boolean deduct(long adId, BigDecimal cost, String bizType, String refEventId) {
        if (cost == null || cost.signum() <= 0) {
            return true;
        }
        int rows = adMapper.deductBudget(adId, cost);
        if (rows == 0) {
            log.info("预算不足，拒绝扣费：ad={}, cost={}, bizType={}, refEventId={}",
                    adId, cost, bizType, refEventId);
            adStateService.markExhausted(adId);
            return false;
        }
        Ad ad = adMapper.selectById(adId);
        BigDecimal balanceAfter = ad == null || ad.getBudgetRemaining() == null
                ? BigDecimal.ZERO : ad.getBudgetRemaining().setScale(4, RoundingMode.HALF_UP);

        BudgetLedger ledger = new BudgetLedger();
        ledger.setAdId(adId);
        ledger.setBizType(bizType);
        ledger.setAmount(cost.setScale(4, RoundingMode.HALF_UP));
        ledger.setBalanceAfter(balanceAfter);
        ledger.setRefEventId(refEventId);
        ledgerMapper.insert(ledger);

        if (balanceAfter.signum() <= 0) {
            adStateService.markExhausted(adId);
        }
        return true;
    }
}
