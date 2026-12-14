package com.adput.platform.advertiser;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.AdOwner;
import com.adput.platform.ad.AdService;
import com.adput.platform.ad.PlacementService;
import com.adput.platform.ad.SlotCodesParser;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.auth.LoginUser;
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
 * 广告主工作台（v1.1 M-P8）：只在本会员范围内操作。
 *
 * <p>范围一律取 JWT 的 {@code memberId}——请求体里的 advertiserId/memberId 一律忽略，
 * 免得改个数字就能看别人的广告。</p>
 */
@Service
public class AdvertiserService {

    private final AdService adService;
    private final PlacementService placementService;
    private final AdvertiserMapper advertiserMapper;
    private final com.adput.platform.ad.mapper.AdSlotMapper adSlotMapper;
    private final com.adput.platform.identity.mapper.MediaSiteMapper mediaSiteMapper;

    public AdvertiserService(AdService adService, PlacementService placementService,
                             AdvertiserMapper advertiserMapper,
                             com.adput.platform.ad.mapper.AdSlotMapper adSlotMapper,
                             com.adput.platform.identity.mapper.MediaSiteMapper mediaSiteMapper) {
        this.adService = adService;
        this.placementService = placementService;
        this.advertiserMapper = advertiserMapper;
        this.adSlotMapper = adSlotMapper;
        this.mediaSiteMapper = mediaSiteMapper;
    }

    /** 可选广告位目录：只列开放中的位，并带上所属站点（前端按站点单选）。 */
    public List<AdvertiserController.SlotOption> slotCatalog() {
        Map<Long, String> siteCodes = new LinkedHashMap<>();
        List<AdvertiserController.SlotOption> options = new ArrayList<>();
        for (AdSlot slot : adSlotMapper.selectList(null)) {
            if (slot.getStatus() == null || slot.getStatus() == 0) {
                continue;
            }
            String siteCode = siteCodes.computeIfAbsent(slot.getMediaSiteId(), id -> {
                com.adput.platform.identity.model.MediaSite site = mediaSiteMapper.selectById(id);
                return site == null ? "site-" + id : site.getSiteCode();
            });
            options.add(new AdvertiserController.SlotOption(slot.getSlotCode(), slot.getSlotName(), siteCode,
                    slot.getCapacity() == null ? 1 : slot.getCapacity(), slot.getStatus()));
        }
        return options;
    }

    /** API-PA1：我的广告分页。 */
    public PageView<AdvertiserView.AdItem> page(String status, int page, int size, LoginUser user) {
        PageView<Ad> raw = adService.page(status, user.memberId(), page, size);
        List<AdvertiserView.AdItem> items = new ArrayList<>(raw.records().size());
        for (Ad ad : raw.records()) {
            items.add(new AdvertiserView.AdItem(ad.getId(), ad.getTitle(), ad.getStatus(),
                    ad.getBidPrice(), ad.getBudgetRemaining(), SlotCodesParser.parse(ad.getSlotCodes()),
                    ad.getRejectReason()));
        }
        return new PageView<>(items, raw.total(), raw.page(), raw.size());
    }

    /** API-PA2：设置投放应答规则（位置 + 人群），不触发重新审核。 */
    public void setPlacement(long adId, List<String> slotCodes, com.adput.common.dto.AdTarget target,
                             LoginUser user) {
        placementService.setPlacement(adId, user.memberId(), user.userId(), slotCodes, target);
    }

    /** API-PA3：下线自己的广告。 */
    public String offline(long adId, LoginUser user) {
        Ad ad = ownAd(adId, user);
        return adService.offline(ad.getId(), user.userId());
    }

    /** API-PA5：修改被驳回广告的内容并重新送审（复用站点提交通道的重投逻辑）。 */
    public AdSubmitResult resubmit(AdSubmitRequest request, LoginUser user) {
        Ad ad = ownAd(request.adId(), user);
        AdSubmitRequest safe = new AdSubmitRequest(null, null, request.title(),
                request.description(), request.creativeType(), request.creativeUrl(), request.landingUrl(),
                request.billingType(), request.bidPrice(), request.budgetTotal(),
                request.scheduleStart(), request.scheduleEnd(), request.target(), ad.getId());
        return adService.submit(safe, new AdOwner(ad.getMemberId(), ad.getAdvertiserId()));
    }

    /** API-PA4：按站点拆分的效果 + 站点流量应答情况。 */
    public AdvertiserView.StatView stat(LocalDate from, LocalDate to, LoginUser user) {
        LocalDate safeFrom = from == null ? LocalDate.now() : from;
        LocalDate safeTo = to == null ? LocalDate.now() : to;
        if (safeTo.isBefore(safeFrom)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "to 不能早于 from");
        }
        LocalDateTime start = safeFrom.atStartOfDay();
        LocalDateTime end = safeTo.plusDays(1).atStartOfDay();

        Map<String, AdvertiserView.SiteStat> bySite = new LinkedHashMap<>();
        long totalImpressions = 0;
        long totalClicks = 0;
        BigDecimal totalCost = BigDecimal.ZERO;
        for (AdvertiserMapper.SiteRow row : advertiserMapper.statBySite(user.memberId(), start, end)) {
            long impressions = countOf(row.getImpressions());
            long clicks = countOf(row.getClicks());
            BigDecimal cost = costOf(row.getAmount());
            totalImpressions += impressions;
            totalClicks += clicks;
            totalCost = totalCost.add(cost);
            bySite.put(row.getSiteCode(), new AdvertiserView.SiteStat(row.getSiteCode(),
                    impressions, clicks, cost, ctrOf(clicks, impressions), 0, 0, 0));
        }
        for (AdvertiserMapper.FlowRow row : advertiserMapper.flowBySite(start, end)) {
            AdvertiserView.SiteStat existing = bySite.get(row.getSiteCode());
            AdvertiserView.SiteStat merged = new AdvertiserView.SiteStat(row.getSiteCode(),
                    existing == null ? 0 : existing.impressions(),
                    existing == null ? 0 : existing.clicks(),
                    existing == null ? BigDecimal.ZERO : existing.cost(),
                    existing == null ? ctrOf(0, 0) : existing.ctr(),
                    countOf(row.getInvited()), countOf(row.getDecided()), countOf(row.getUnfilled()));
            bySite.put(row.getSiteCode(), merged);
        }
        return new AdvertiserView.StatView(totalImpressions, totalClicks, totalCost,
                ctrOf(totalClicks, totalImpressions), new ArrayList<>(bySite.values()));
    }

    private Ad ownAd(long adId, LoginUser user) {
        Ad ad = adService.get(adId);
        if (!Long.valueOf(user.memberId()).equals(ad.getMemberId())) {
            throw new BizException(ErrorCode.NO_PERMISSION, "该广告不属于当前会员");
        }
        return ad;
    }

    private static BigDecimal ctrOf(long clicks, long impressions) {
        if (impressions <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(clicks * 100.0 / impressions).setScale(2, RoundingMode.HALF_UP);
    }

    private static long countOf(Long value) {
        return value == null ? 0L : value;
    }

    private static BigDecimal costOf(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : value.setScale(4, RoundingMode.HALF_UP);
    }
}
