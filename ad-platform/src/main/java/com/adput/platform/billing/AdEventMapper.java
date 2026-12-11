package com.adput.platform.billing;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface AdEventMapper extends BaseMapper<AdEvent> {

    @Select("SELECT * FROM ad_event WHERE event_id = #{eventId} LIMIT 1")
    AdEvent selectByEventId(@Param("eventId") String eventId);

    @Update("UPDATE ad_event SET cost = #{cost} WHERE id = #{id}")
    int updateCost(@Param("id") Long id, @Param("cost") BigDecimal cost);

    @Select("SELECT COALESCE(SUM(cost), 0) FROM ad_event WHERE ad_id = #{adId} AND occurred_at >= #{from}")
    BigDecimal sumCostSince(@Param("adId") Long adId, @Param("from") java.time.LocalDateTime from);
}
