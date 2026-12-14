package com.adput.platform.publisher;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.auth.LoginUser;
import com.adput.platform.identity.mapper.MediaSiteMapper;
import com.adput.platform.identity.model.MediaSite;
import com.adput.platform.report.StatService;
import com.adput.platform.report.StatViews;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 媒体工作台（v1.1 M-P9）：范围 = {@code media_site.member_id = JWT.memberId}。
 *
 * <p>媒体只有「启停 + 看数据 + 看结算单」三件事，没有改价、没有改容量——
 * 投放规则归广告主，审核归平台管理员。</p>
 */
@Service
public class PublisherService {

    private final MediaSiteMapper mediaSiteMapper;
    private final AdSlotMapper adSlotMapper;
    private final PublisherMapper publisherMapper;
    private final StatService statService;

    public PublisherService(MediaSiteMapper mediaSiteMapper, AdSlotMapper adSlotMapper,
                            PublisherMapper publisherMapper, StatService statService) {
        this.mediaSiteMapper = mediaSiteMapper;
        this.adSlotMapper = adSlotMapper;
        this.publisherMapper = publisherMapper;
        this.statService = statService;
    }

    /** API-PB1：我的广告位。 */
    public List<PublisherView.SlotItem> slots(LoginUser user) {
        List<PublisherView.SlotItem> items = new ArrayList<>();
        for (MediaSite site : mySites(user)) {
            for (AdSlot slot : adSlotMapper.selectByMediaSiteId(site.getId())) {
                items.add(new PublisherView.SlotItem(slot.getId(), slot.getSlotCode(), slot.getSlotName(),
                        slot.getForm(), slot.getCapacity() == null ? 1 : slot.getCapacity(),
                        slot.getStatus() == null ? 0 : slot.getStatus()));
            }
        }
        return items;
    }

    /** API-PB2：启停自己的广告位。 */
    public PublisherView.SlotItem setStatus(String slotCode, int status, LoginUser user) {
        if (status != 0 && status != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "status 只能是 0（关闭）或 1（开放）");
        }
        AdSlot slot = adSlotMapper.selectBySlotCode(slotCode == null ? "" : slotCode.trim().toLowerCase());
        if (slot == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告位不存在：" + slotCode);
        }
        List<MediaSite> mine = mySites(user);
        boolean owned = mine.stream().anyMatch(site -> site.getId().equals(slot.getMediaSiteId()));
        if (!owned) {
            throw new BizException(ErrorCode.NO_PERMISSION, "该广告位不属于当前媒体会员");
        }
        AdSlot patch = new AdSlot();
        patch.setId(slot.getId());
        patch.setStatus(status);
        adSlotMapper.updateById(patch);
        return new PublisherView.SlotItem(slot.getId(), slot.getSlotCode(), slot.getSlotName(),
                slot.getForm(), slot.getCapacity() == null ? 1 : slot.getCapacity(), status);
    }

    /** API-PB3：分位分日效果 + 未填充率。 */
    public PublisherView.StatView stat(LocalDate from, LocalDate to, LoginUser user) {
        DateRange range = rangeOf(from, to);
        Map<String, PublisherView.SlotStatRow> byKey = new LinkedHashMap<>();
        for (MediaSite site : mySites(user)) {
            for (PublisherMapper.SlotDayRow row : publisherMapper.eventBySlotDay(site.getId(),
                    range.start(), range.end())) {
                String key = row.getSlotCode() + "|" + row.getStatDate();
                byKey.put(key, new PublisherView.SlotStatRow(row.getSlotCode(), row.getStatDate(),
                        countOf(row.getImpressions()), countOf(row.getClicks()),
                        ctrOf(countOf(row.getClicks()), countOf(row.getImpressions())), 0, 0, rateOf(0, 0)));
            }
            for (PublisherMapper.RequestDayRow row : publisherMapper.requestBySlotDay(site.getId(),
                    range.start(), range.end())) {
                String key = row.getSlotCode() + "|" + row.getStatDate();
                PublisherView.SlotStatRow existing = byKey.get(key);
                long requests = countOf(row.getRequests());
                long unfilled = countOf(row.getUnfilled());
                byKey.put(key, new PublisherView.SlotStatRow(row.getSlotCode(), row.getStatDate(),
                        existing == null ? 0 : existing.impressions(),
                        existing == null ? 0 : existing.clicks(),
                        existing == null ? ctrOf(0, 0) : existing.ctr(),
                        requests, unfilled, rateOf(unfilled, requests)));
            }
        }
        long impressions = 0;
        long clicks = 0;
        long requests = 0;
        long unfilled = 0;
        List<PublisherView.SlotStatRow> rows = new ArrayList<>(byKey.values());
        for (PublisherView.SlotStatRow row : rows) {
            impressions += row.impressions();
            clicks += row.clicks();
            requests += row.requests();
            unfilled += row.unfilled();
        }
        return new PublisherView.StatView(impressions, clicks, ctrOf(clicks, impressions),
                requests, unfilled, rateOf(unfilled, requests), rows);
    }

    /** API-PB4：结算单（按日），复用日结产出的 settlement_daily。 */
    public StatViews.SettlementView settlement(LocalDate from, LocalDate to, LoginUser user) {
        DateRange range = rangeOf(from, to);
        BigDecimal total = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        Map<LocalDate, StatViews.SettlementRecord> byDate = new LinkedHashMap<>();
        for (MediaSite site : mySites(user)) {
            StatViews.SettlementView one = statService.settlement(site.getSiteCode(), from, to);
            for (StatViews.SettlementRecord record : one.records()) {
                StatViews.SettlementRecord existing = byDate.get(record.statDate());
                if (existing == null) {
                    byDate.put(record.statDate(), record);
                } else {
                    byDate.put(record.statDate(), new StatViews.SettlementRecord(record.statDate(),
                            existing.impressions() + record.impressions(),
                            existing.clicks() + record.clicks(), existing.revenue().add(record.revenue())));
                }
            }
        }
        for (StatViews.SettlementRecord record : byDate.values()) {
            total = total.add(record.revenue());
        }
        return new StatViews.SettlementView(total.scale() > 4 ? total.setScale(4, RoundingMode.HALF_UP) : total,
                new ArrayList<>(byDate.values()));
    }

    private List<MediaSite> mySites(LoginUser user) {
        List<MediaSite> sites = mediaSiteMapper.selectByMemberId(user.memberId());
        if (sites.isEmpty()) {
            throw new BizException(ErrorCode.NO_PERMISSION, "当前账号没有登记任何媒体站点");
        }
        return sites;
    }

    private static DateRange rangeOf(LocalDate from, LocalDate to) {
        LocalDate safeFrom = from == null ? LocalDate.now() : from;
        LocalDate safeTo = to == null ? LocalDate.now() : to;
        if (safeTo.isBefore(safeFrom)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "to 不能早于 from");
        }
        return new DateRange(safeFrom.atStartOfDay(), safeTo.plusDays(1).atStartOfDay());
    }

    private static BigDecimal ctrOf(long clicks, long impressions) {
        if (impressions <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(clicks * 100.0 / impressions).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal rateOf(long part, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100.0 / total).setScale(2, RoundingMode.HALF_UP);
    }

    private static long countOf(Long value) {
        return value == null ? 0L : value;
    }

    private record DateRange(LocalDateTime start, LocalDateTime end) {
    }
}
