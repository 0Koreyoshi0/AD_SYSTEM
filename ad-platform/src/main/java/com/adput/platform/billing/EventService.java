package com.adput.platform.billing;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.BillingType;
import com.adput.common.constant.EventType;
import com.adput.common.dto.AdEventBatchResult;
import com.adput.common.dto.AdEventItem;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 事件接入：先校验、再幂等、最后计费。计费是「尽力而为」——事件本身必须入库，
 * 计费失败只能少收钱，不能丢数据。
 */
@Service
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);
    private static final int MAX_BATCH = 50;
    private static final long MAX_CLOCK_SKEW_SECONDS = 600;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final AdEventMapper adEventMapper;
    private final AdMapper adMapper;
    private final FrequencyGuard frequencyGuard;
    private final BudgetService budgetService;

    public EventService(AdEventMapper adEventMapper, AdMapper adMapper, FrequencyGuard frequencyGuard,
                        BudgetService budgetService) {
        this.adEventMapper = adEventMapper;
        this.adMapper = adMapper;
        this.frequencyGuard = frequencyGuard;
        this.budgetService = budgetService;
    }

    public AdEventBatchResult ingest(String siteCode, List<AdEventItem> events) {
        if (events == null || events.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "events 不能为空");
        }
        if (events.size() > MAX_BATCH) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单批最多 " + MAX_BATCH + " 条事件");
        }
        int accepted = 0;
        int duplicated = 0;
        int rejected = 0;
        BigDecimal totalCost = ZERO;

        for (AdEventItem item : events) {
            if (item == null || item.eventId() == null || item.eventId().isBlank() || item.adId() == null
                    || item.occurredAt() == null) {
                rejected++;
                continue;
            }
            EventType eventType = parseEventType(item.eventType());
            if (eventType == null) {
                rejected++;
                continue;
            }
            long skew = Math.abs(Duration.between(item.occurredAt(), LocalDateTime.now()).toSeconds());
            if (skew > MAX_CLOCK_SKEW_SECONDS) {
                rejected++;
                continue;
            }
            // 快路径查重：绝大多数重复在这里就挡掉了，不产生异常开销
            if (adEventMapper.selectByEventId(item.eventId()) != null) {
                duplicated++;
                continue;
            }
            Ad ad = adMapper.selectById(item.adId());
            if (ad == null) {
                rejected++;
                continue;
            }
            AdEvent row = buildRow(siteCode, item, eventType);
            try {
                adEventMapper.insert(row);
            } catch (DuplicateKeyException e) {
                // 并发同 eventId：唯一键兜底，只算重复，不重复计费
                duplicated++;
                continue;
            }
            accepted++;
            // v1.1 FR-P20：先累加计数（曝光/点击都要算，哪怕频次闸挡掉了计费），再走计费
            boolean impression = eventType == EventType.IMPRESSION;
            adMapper.incrementCounters(item.adId(), impression ? 1L : 0L, impression ? 0L : 1L);
            if (!frequencyGuard.allow(item.uid(), item.adId(), eventType, item.sessionId())) {
                continue;
            }
            BigDecimal cost = BillingCalculator.cost(parseBillingType(ad.getBillingType()),
                    ad.getBidPrice(), eventType);
            if (cost.signum() > 0) {
                // 扣费成功才写事件成本与累计；预算不足则广告被置 EXHAUSTED，事件保留但成本为 0
                String bizType = eventType == EventType.IMPRESSION ? "EXPOSE" : "CLICK";
                if (budgetService.deduct(item.adId(), cost, bizType, item.eventId())) {
                    adEventMapper.updateCost(row.getId(), cost);
                    totalCost = totalCost.add(cost);
                }
            }
        }
        log.debug("事件接入 site={} accepted={} duplicated={} rejected={} cost={}",
                siteCode, accepted, duplicated, rejected, totalCost);
        return new AdEventBatchResult(accepted, duplicated, rejected, totalCost);
    }

    private AdEvent buildRow(String siteCode, AdEventItem item, EventType eventType) {
        AdEvent row = new AdEvent();
        row.setEventId(item.eventId());
        row.setRequestId(item.requestId());
        row.setAdId(item.adId());
        row.setSlotId(item.slotId() == null ? 0L : item.slotId());
        row.setUid(item.uid());
        row.setEventType(eventType.name());
        row.setSiteCode(siteCode);
        row.setCost(ZERO);
        row.setOccurredAt(item.occurredAt());
        return row;
    }

    private static EventType parseEventType(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return EventType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static BillingType parseBillingType(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return BillingType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
