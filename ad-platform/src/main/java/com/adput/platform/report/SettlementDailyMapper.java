package com.adput.platform.report;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SettlementDailyMapper {

    /** uk_site_date 保证「重跑同一天不重复累加」。 */
    @Insert("INSERT INTO settlement_daily (media_site_id, stat_date, impressions, clicks, revenue) "
            + "VALUES (#{mediaSiteId}, #{statDate}, #{impressions}, #{clicks}, #{revenue}) "
            + "ON DUPLICATE KEY UPDATE impressions = VALUES(impressions), clicks = VALUES(clicks), "
            + "revenue = VALUES(revenue)")
    int upsert(@Param("mediaSiteId") long mediaSiteId, @Param("statDate") LocalDate statDate,
               @Param("impressions") long impressions, @Param("clicks") long clicks,
               @Param("revenue") BigDecimal revenue);

    @Select("SELECT stat_date AS stat_date, impressions, clicks, revenue AS amount FROM settlement_daily "
            + "WHERE media_site_id = #{mediaSiteId} AND stat_date BETWEEN #{from} AND #{to} ORDER BY stat_date")
    List<DailyAgg> selectRange(@Param("mediaSiteId") long mediaSiteId, @Param("from") LocalDate from,
                               @Param("to") LocalDate to);
}
