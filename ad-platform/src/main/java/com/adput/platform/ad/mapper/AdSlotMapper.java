package com.adput.platform.ad.mapper;

import com.adput.platform.ad.model.AdSlot;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdSlotMapper extends BaseMapper<AdSlot> {

    @Select("SELECT * FROM ad_slot WHERE slot_code = #{slotCode} LIMIT 1")
    AdSlot selectBySlotCode(@Param("slotCode") String slotCode);
}
