package com.adput.platform.report;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface AdStatDailyMapper {

    /** 重跑幂等：直接覆盖为本次聚合值，而不是累加。 */
    @Insert("INSERT INTO ad_stat_daily (ad_id, stat_date, impressions, clicks, cost) "
            + "VALUES (#{adId}, #{statDate}, #{impressions}, #{clicks}, #{cost}) "
            + "ON DUPLICATE KEY UPDATE impressions = VALUES(impressions), clicks = VALUES(clicks), "
            + "cost = VALUES(cost)")
    int upsert(@Param("adId") long adId, @Param("statDate") LocalDate statDate,
               @Param("impressions") long impressions, @Param("clicks") long clicks,
               @Param("cost") BigDecimal cost);

    @Select("SELECT stat_date AS stat_date, impressions, clicks, cost AS amount FROM ad_stat_daily "
            + "WHERE ad_id = #{adId} AND stat_date BETWEEN #{from} AND #{to} ORDER BY stat_date")
    List<DailyAgg> selectRange(@Param("adId") long adId, @Param("from") LocalDate from,
                               @Param("to") LocalDate to);
}
