package com.adput.platform.report;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.platform.billing.AdEventMapper;
import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.model.MediaSite;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计与日结。
 *
 * <p>分桶依据是 <b>occurred_at</b>（事件真实发生时间），不是 created_at（入库时间）：
 * 晚到的补报事件要落回它真正发生的那一天，重跑日结后自然收敛。</p>
 */
@Service
public class StatService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final AdEventMapper adEventMapper;
    private final AdStatDailyMapper adStatDailyMapper;
    private final SettlementDailyMapper settlementDailyMapper;
    private final MediaSiteMapper mediaSiteMapper;

    public StatService(AdEventMapper adEventMapper, AdStatDailyMapper adStatDailyMapper,
                       SettlementDailyMapper settlementDailyMapper, MediaSiteMapper mediaSiteMapper) {
        this.adEventMapper = adEventMapper;
        this.adStatDailyMapper = adStatDailyMapper;
        this.settlementDailyMapper = settlementDailyMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    /** API-11：广告效果（实时聚合 ad_event，今天的数据立刻可见）。 */
    public StatViews.AdStatView adStat(long adId, LocalDate from, LocalDate to) {
        LocalDate safeFrom = from == null ? LocalDate.now() : from;
        LocalDate safeTo = to == null ? LocalDate.now() : to;
        if (safeTo.isBefore(safeFrom)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "to 不能早于 from");
        }
        List<DailyAgg> rows = adEventMapper.aggByAdDay(adId, safeFrom.atStartOfDay(),
                safeTo.plusDays(1).atStartOfDay());
        Map<LocalDate, DailyAgg> byDate = new HashMap<>();
        for (DailyAgg row : rows) {
            byDate.put(row.getStatDate(), row);
        }
        List<StatViews.Daily> daily = new ArrayList<>();
        long impressions = 0;
        long clicks = 0;
        BigDecimal cost = ZERO;
        for (LocalDate date = safeFrom; !date.isAfter(safeTo); date = date.plusDays(1)) {
            DailyAgg row = byDate.get(date);
            long imp = row == null ? 0L : countOf(row.getImpressions());
            long clk = row == null ? 0L : countOf(row.getClicks());
            BigDecimal amount = row == null ? ZERO : scale(row.getAmount());
            impressions += imp;
            clicks += clk;
            cost = cost.add(amount);
            daily.add(new StatViews.Daily(date, imp, clk, amount));
        }
        BigDecimal ctr = impressions == 0 ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(clicks * 100.0 / impressions).setScale(2, RoundingMode.HALF_UP);
        return new StatViews.AdStatView(new StatViews.Summary(impressions, clicks, cost, ctr), daily);
    }

    /** API-12：媒体日结单（读 settlement_daily，由日结任务产出）。 */
    public StatViews.SettlementView settlement(String siteCode, LocalDate from, LocalDate to) {
        if (siteCode == null || siteCode.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "siteCode 不能为空");
        }
        Long mediaSiteId = idOf(siteCode.trim());
        if (mediaSiteId == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未知站点：" + siteCode);
        }
        LocalDate safeFrom = from == null ? LocalDate.now() : from;
        LocalDate safeTo = to == null ? LocalDate.now() : to;
        List<DailyAgg> rows = settlementDailyMapper.selectRange(mediaSiteId, safeFrom, safeTo);
        BigDecimal total = ZERO;
        List<StatViews.SettlementRecord> records = new ArrayList<>();
        for (DailyAgg row : rows) {
            BigDecimal revenue = scale(row.getAmount());
            total = total.add(revenue);
            records.add(new StatViews.SettlementRecord(row.getStatDate(), countOf(row.getImpressions()),
                    countOf(row.getClicks()), revenue));
        }
        return new StatViews.SettlementView(total, records);
    }

    /** 日结：把某天的 ad_event 聚合进 ad_stat_daily + settlement_daily（幂等，可重复跑）。 */
    @Transactional
    public int runFor(LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime toExclusive = date.plusDays(1).atStartOfDay();
        int written = 0;
        for (AdEventMapper.AdDailyRow row : adEventMapper.aggAdRows(from, toExclusive)) {
            adStatDailyMapper.upsert(row.getAdId(), date, countOf(row.getImpressions()),
                    countOf(row.getClicks()), scale(row.getAmount()));
            written++;
        }
        for (AdEventMapper.SiteDailyRow row : adEventMapper.aggSiteRows(from, toExclusive)) {
            Long mediaSiteId = idOf(row.getSiteCode());
            if (mediaSiteId == null) {
                continue;
            }
            settlementDailyMapper.upsert(mediaSiteId, date, countOf(row.getImpressions()),
                    countOf(row.getClicks()), scale(row.getAmount()));
        }
        return written;
    }

    /** site_code → media_site.id；站点不存在返回 null（日结时跳过）。 */
    private Long idOf(String siteCode) {
        MediaSite site = mediaSiteMapper.selectBySiteCode(siteCode);
        return site == null ? null : site.getId();
    }

    private static long countOf(Long value) {
        return value == null ? 0L : value;
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(4, RoundingMode.HALF_UP);
    }
}
