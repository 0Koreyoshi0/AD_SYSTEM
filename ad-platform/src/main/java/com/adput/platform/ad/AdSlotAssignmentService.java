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
 * <p>核心不变式：<b>同一条广告在同一个站点最多只占一个广告位</b>。
 * 由唯一键 (ad_id, media_site_id) 兜底，上层「已在本站占位就跳过」的过滤保证不会来回换位。</p>
 *
 * <p>保留与释放：只要广告还能投就保留绑定；广告下线/驳回/审核中/预算耗尽/过期/删除，
 * 或者位被删/禁用/不属于该站点，立刻删除绑定把空位放出来。手工配置广告不写绑定表。</p>
 */
@Service
public class AdSlotAssignmentService {

    /** 分配来源：定向命中。 */
    public static final String SOURCE_MATCH = "MATCH";
    /** 分配来源：未登录随机。 */
    public static final String SOURCE_RANDOM = "RANDOM";
    /** 分配来源：可投池兜底。 */
    public static final String SOURCE_FALLBACK = "FALLBACK";

    private static final Logger log = LoggerFactory.getLogger(AdSlotAssignmentService.class);

    private final AdSlotAssignmentMapper assignmentMapper;
    private final AdMapper adMapper;
    private final AdSlotMapper adSlotMapper;

    public AdSlotAssignmentService(AdSlotAssignmentMapper assignmentMapper, AdMapper adMapper,
                                   AdSlotMapper adSlotMapper) {
        this.assignmentMapper = assignmentMapper;
        this.adMapper = adMapper;
        this.adSlotMapper = adSlotMapper;
    }

    /** 占用位：同一广告同一站点永远只留一行（唯一键 + ON DUPLICATE KEY UPDATE）。 */
    public void occupy(long adId, long mediaSiteId, String slotCode, String source) {
        AdSlotAssignment row = new AdSlotAssignment();
        row.setAdId(adId);
        row.setMediaSiteId(mediaSiteId);
        row.setSlotCode(normalize(slotCode));
        row.setSource(source == null ? SOURCE_MATCH : source);
        row.setAssignedAt(LocalDateTime.now());
        assignmentMapper.upsert(row);
        log.debug("广告 {} 占用站点 {} 的广告位 {}", adId, mediaSiteId, row.getSlotCode());
    }

    /** 某站点上「已被其它广告位占用」的广告 ID 集合（按位批量查，避免逐条）。 */
    public Set<Long> occupiedElsewhereIds(long mediaSiteId, String slotCode) {
        List<Long> ids = assignmentMapper.selectOccupiedElsewhereIds(mediaSiteId, normalize(slotCode));
        return ids == null ? Set.of() : new HashSet<>(ids);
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
            log.info("释放广告位占位：广告 {} 站点 {} 位 {}（{}）",
                    row.getAdId(), row.getMediaSiteId(), row.getSlotCode(), reason);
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

    private static String normalize(String slotCode) {
        return slotCode == null ? "" : slotCode.trim().toLowerCase();
    }
}
