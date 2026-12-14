package com.adput.platform.advertiser;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 广告主维度统计（v1.1 API-PA4）。
 *
 * <p>{@code ad_stat_daily} 没有站点维度，因此这里直接聚合 {@code ad_event}——
 * 事件里有 {@code site_code}，能回答「我的广告在哪个站跑出多少效果」。</p>
 */
@Mapper
public interface AdvertiserMapper {

    @Select("SELECT e.site_code AS site_code, "
            + "SUM(CASE WHEN e.event_type = 'IMPRESSION' THEN 1 ELSE 0 END) AS impressions, "
            + "SUM(CASE WHEN e.event_type = 'CLICK' THEN 1 ELSE 0 END) AS clicks, "
            + "COALESCE(SUM(e.cost), 0) AS amount "
            + "FROM ad_event e JOIN advertiser_ad a ON a.id = e.ad_id "
            + "WHERE a.member_id = #{memberId} AND e.occurred_at >= #{from} AND e.occurred_at < #{to} "
            + "GROUP BY e.site_code ORDER BY e.site_code")
    List<SiteRow> statBySite(@Param("memberId") long memberId,
                             @Param("from") LocalDateTime from,
                             @Param("to") LocalDateTime to);

    /**
     * 站点级「应答」数据：invited=被邀请参投的候选数，decided=应答投的条数，unfilled=未填充请求数。
     * 邀请发生在广告位维度（一条请求邀请多条广告），因此按站点聚合，不按单条广告拆分。
     */
    @Select("SELECT m.site_code AS site_code, "
            + "COALESCE(SUM(l.invited_cnt), 0) AS invited, "
            + "COALESCE(SUM(l.decided_cnt), 0) AS decided, "
            + "SUM(CASE WHEN l.returned_cnt = 0 THEN 1 ELSE 0 END) AS unfilled "
            + "FROM ad_request_log l "
            + "JOIN ad_slot s ON s.slot_code = l.slot_code "
            + "JOIN media_site m ON m.id = s.media_site_id "
            + "WHERE l.created_at >= #{from} AND l.created_at < #{to} "
            + "GROUP BY m.site_code ORDER BY m.site_code")
    List<FlowRow> flowBySite(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 站点效果行。 */
    class SiteRow {
        private String siteCode;
        private Long impressions;
        private Long clicks;
        private BigDecimal amount;

        public String getSiteCode() { return siteCode; }
        public void setSiteCode(String siteCode) { this.siteCode = siteCode; }
        public Long getImpressions() { return impressions; }
        public void setImpressions(Long impressions) { this.impressions = impressions; }
        public Long getClicks() { return clicks; }
        public void setClicks(Long clicks) { this.clicks = clicks; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
    }

    /** 站点流量应答行。 */
    class FlowRow {
        private String siteCode;
        private Long invited;
        private Long decided;
        private Long unfilled;

        public String getSiteCode() { return siteCode; }
        public void setSiteCode(String siteCode) { this.siteCode = siteCode; }
        public Long getInvited() { return invited; }
        public void setInvited(Long invited) { this.invited = invited; }
        public Long getDecided() { return decided; }
        public void setDecided(Long decided) { this.decided = decided; }
        public Long getUnfilled() { return unfilled; }
        public void setUnfilled(Long unfilled) { this.unfilled = unfilled; }
    }
}
