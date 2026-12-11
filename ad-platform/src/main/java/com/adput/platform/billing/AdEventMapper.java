package com.adput.platform.billing;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.adput.platform.report.DailyAgg;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdEventMapper extends BaseMapper<AdEvent> {

    @Select("SELECT * FROM ad_event WHERE event_id = #{eventId} LIMIT 1")
    AdEvent selectByEventId(@Param("eventId") String eventId);

    @Update("UPDATE ad_event SET cost = #{cost} WHERE id = #{id}")
    int updateCost(@Param("id") Long id, @Param("cost") BigDecimal cost);

    @Select("SELECT COALESCE(SUM(cost), 0) FROM ad_event WHERE ad_id = #{adId} AND occurred_at >= #{from}")
    BigDecimal sumCostSince(@Param("adId") Long adId, @Param("from") LocalDateTime from);

    /** 单广告按天聚合（API-11）。 */
    @Select("SELECT DATE(occurred_at) AS stat_date, "
            + "SUM(CASE WHEN event_type = 'IMPRESSION' THEN 1 ELSE 0 END) AS impressions, "
            + "SUM(CASE WHEN event_type = 'CLICK' THEN 1 ELSE 0 END) AS clicks, "
            + "COALESCE(SUM(cost), 0) AS amount "
            + "FROM ad_event WHERE ad_id = #{adId} AND occurred_at >= #{from} AND occurred_at < #{to} "
            + "GROUP BY DATE(occurred_at) ORDER BY stat_date")
    List<DailyAgg> aggByAdDay(@Param("adId") long adId, @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to);

    /** 日结：按广告聚合某一天。 */
    @Select("SELECT ad_id, SUM(CASE WHEN event_type = 'IMPRESSION' THEN 1 ELSE 0 END) AS impressions, "
            + "SUM(CASE WHEN event_type = 'CLICK' THEN 1 ELSE 0 END) AS clicks, "
            + "COALESCE(SUM(cost), 0) AS amount "
            + "FROM ad_event WHERE occurred_at >= #{from} AND occurred_at < #{to} GROUP BY ad_id")
    List<AdDailyRow> aggAdRows(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 日结：按站点聚合某一天。 */
    @Select("SELECT site_code, SUM(CASE WHEN event_type = 'IMPRESSION' THEN 1 ELSE 0 END) AS impressions, "
            + "SUM(CASE WHEN event_type = 'CLICK' THEN 1 ELSE 0 END) AS clicks, "
            + "COALESCE(SUM(cost), 0) AS amount "
            + "FROM ad_event WHERE occurred_at >= #{from} AND occurred_at < #{to} GROUP BY site_code")
    List<SiteDailyRow> aggSiteRows(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 广告维度聚合结果。 */
    class AdDailyRow extends DailyAgg {
        private Long adId;

        public Long getAdId() { return adId; }
        public void setAdId(Long adId) { this.adId = adId; }
    }

    /** 站点维度聚合结果。 */
    class SiteDailyRow extends DailyAgg {
        private String siteCode;

        public String getSiteCode() { return siteCode; }
        public void setSiteCode(String siteCode) { this.siteCode = siteCode; }
    }
}
