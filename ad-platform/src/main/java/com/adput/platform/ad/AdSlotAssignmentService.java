package com.adput.platform.ad;

import com.adput.common.constant.AdStatus;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.mapper.AdSlotAssignmentMapper;
import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.Ad;
import com.adput.platform.ad.model.AdSlot;
import com.adput.platform.ad.model.AdSlotAssignment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 广告位现场分配绑定（需求终稿 §2/§3）。
 *
 * <p>核心不变式：<b>对同一个用户，同一条广告在同一个站点最多只占一个广告位</b>。
 * 由唯一键 (uid, ad_id, media_site_id) 兜底；不同用户的分配互相独立，因此每个人都能拿到
 * 与自己画像最匹配的广告。</p>
 *
 * <p>绑定是「决策缓存」而非永久占位：{@code expire_at} 到期即重新决策；用户产生新的浏览行为时
 * 由监听器清掉该用户的绑定；广告下线/驳回/预算耗尽/改手工位时立刻释放。</p>
 */
@Service
public class AdSlotAssignmentService {

    /** 分配来源：定向命中。 */
    public static final String SOURCE_MATCH = "MATCH";
    /** 分配来源：未登录随机。 */
    public static final String SOURCE_RANDOM = "RANDOM";
    /** 分配来源：可投池兜底。 */
    public static final String SOURCE_FALLBACK = "FALLBACK";
    /** 未登录请求的绑定键（站点级共用一套分配，同样受 TTL 管）。 */
    public static final String ANON_UID = "ANON";

    private static final Logger log = LoggerFactory.getLogger(AdSlotAssignmentService.class);

    private final AdSlotAssignmentMapper assignmentMapper;
    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;
    private final long ttlMinutes;

    public AdSlotAssignmentService(AdSlotAssignmentMapper assignmentMapper, AdMapper adMapper,
                                   AdSlotMapper adSlotMapper,
                                   @Value("${adput.platform.assignment-ttl-minutes:30}") long ttlMinutes) {
        this.assignmentMapper = assignmentMapper;
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
        this.ttlMinutes = ttlMinutes;
    }

    /** 占用位：同一用户同一广告同一站点永远只留一行（唯一键 + ON DUPLICATE KEY UPDATE）。 */
    public void occupy(String uid, long adId, long mediaSiteId, String slotCode, String source) {
        LocalDateTime now = LocalDateTime.now();
        AdSlotAssignment row = new AdSlotAssignment();
        row.setUid(normalizeUid(uid));
        row.setAdId(adId);
        row.setMediaSiteId(mediaSiteId);
        row.setSlotCode(normalize(slotCode));
        row.setSource(source == null ? SOURCE_MATCH : source);
        row.setAssignedAt(now);
        row.setExpireAt(now.plusMinutes(Math.max(ttlMinutes, 1L)));
        assignmentMapper.upsert(row);
        log.debug("用户 {} 的广告 {} 占用站点 {} 的广告位 {}（{} 分钟后过期）",
                row.getUid(), adId, mediaSiteId, row.getSlotCode(), Math.max(ttlMinutes, 1L));
    }

    /** 该用户在该站点上「已被其它广告位占用」的广告 ID 集合（只算未过期的）。 */
    public Set<Long> occupiedElsewhereIds(String uid, long mediaSiteId, String slotCode) {
        List<Long> ids = assignmentMapper.selectOccupiedElsewhereIds(
                normalizeUid(uid), mediaSiteId, normalize(slotCode), LocalDateTime.now());
        return ids == null ? Set.of() : new HashSet<>(ids);
    }

    /** 某用户在某站点的有效绑定（排查/用例用）。 */
    public List<AdSlotAssignment> ofUserSite(String uid, long mediaSiteId) {
        return assignmentMapper.selectByUidAndSite(normalizeUid(uid), mediaSiteId, LocalDateTime.now());
    }

    /** 某广告的全部绑定（广告主/运维排查用）。 */
    public List<AdSlotAssignment> ofAd(long adId) {
        return assignmentMapper.selectByAd(adId);
    }

    /** 投放规则变更后旧分配作废：下次请求按新规则重新分配（可能换位）。 */
    public int release(long adId) {
        int removed = assignmentMapper.deleteByAd(adId);
        if (removed > 0) {
            log.info("广告 {} 的投放规则变更，释放 {} 条广告位占位", adId, removed);
        }
        return removed;
    }

    /**
     * 行为上报后清掉该用户的绑定：让「最近兴趣」在下一次请求立即生效，不必干等 TTL。
     *
     * @return 清掉的绑定条数
     */
    public int releaseByUid(String uid) {
        int removed = assignmentMapper.deleteByUid(normalizeUid(uid));
        if (removed > 0) {
            log.info("用户 {} 有新行为，释放 {} 条广告位占位，下次请求重新按画像决策", uid, removed);
        }
        return removed;
    }

    /** 清理过期绑定（每请求顺带跑一次，量很小）。 */
    public int releaseExpired(LocalDateTime now) {
        int removed = assignmentMapper.deleteExpired(now);
        if (removed > 0) {
            log.info("清理过期广告位占位 {} 条（{}）", removed, now);
        }
        return removed;
    }

    /**
     * 清理失效绑定：只要广告还能投就保留，不能投立刻释放。
     *
     * @return 释放条数
     */
    public int releaseInvalid(LocalDateTime now) {
        List<AdSlotAssignment> rows = assignmentMapper.selectList(null);
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int released = 0;
        for (AdSlotAssignment row : rows) {
            String reason = invalidReason(row, now);
            if (reason == null) {
                continue;
            }
            assignmentMapper.deleteById(row.getId());
            released++;
            log.info("释放广告位占位：用户 {} 广告 {} 站点 {} 位 {}（{}）",
                    row.getUid(), row.getAdId(), row.getMediaSiteId(), row.getSlotCode(), reason);
        }
        return released;
    }

    /** 绑定失效的原因；返回 null 表示仍然有效（展示给日志用）。 */
    private String invalidReason(AdSlotAssignment row, LocalDateTime now) {
        Ad ad = row.getAdId() == null ? null : adMapper.selectById(row.getAdId());
        if (ad == null) {
            return "广告已删除";
        }
        if (!AdStatus.ONLINE.name().equals(ad.getStatus())) {
            return "广告状态 " + ad.getStatus() + " 不可投";
        }
        if (ad.getScheduleStart() != null && ad.getScheduleStart().isAfter(now)) {
            return "排期未开始";
        }
        if (ad.getScheduleEnd() != null && ad.getScheduleEnd().isBefore(now)) {
            return "排期已结束";
        }
        if (ad.getBudgetRemaining() == null || ad.getBudgetRemaining().compareTo(BigDecimal.ZERO) <= 0) {
            return "预算已耗尽";
        }
        if (!SlotCodesParser.parse(ad.getSlotCodes()).isEmpty()) {
            return "广告已改为手工配置投放位";
        }
        AdSlot slot = row.getSlotCode() == null ? null : adSlotMapper.selectBySlotCode(row.getSlotCode());
        if (slot == null) {
            return "广告位已删除";
        }
        if (slot.getStatus() == null || slot.getStatus() == 0) {
            return "广告位已禁用";
        }
        if (!Objects.equals(slot.getMediaSiteId(), row.getMediaSiteId())) {
            return "广告位不属于该站点";
        }
        return null;
    }

    /** 空白 UID 一律归到 ANON，避免每个匿名请求各建一套绑定。 */
    private static String normalizeUid(String uid) {
        return uid == null || uid.isBlank() ? ANON_UID : uid.trim();
    }

    private static String normalize(String slotCode) {
        return slotCode == null ? "" : slotCode.trim().toLowerCase();
    }
}