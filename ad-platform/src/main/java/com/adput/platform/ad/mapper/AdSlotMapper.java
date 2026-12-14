package com.adput.platform.ad.mapper;

import com.adput.platform.ad.model.AdSlot;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdSlotMapper extends BaseMapper<AdSlot> {

    @Select("SELECT * FROM ad_slot WHERE slot_code = #{slotCode} LIMIT 1")
    AdSlot selectBySlotCode(@Param("slotCode") String slotCode);

    /** 某媒体站的全部广告位（媒体工作台用）。 */
    @Select("SELECT * FROM ad_slot WHERE media_site_id = #{mediaSiteId} ORDER BY id")
    List<AdSlot> selectByMediaSiteId(@Param("mediaSiteId") Long mediaSiteId);
}
