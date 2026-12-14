package com.adput.platform.ad.mapper;

import com.adput.platform.ad.model.AdSlotAssignment;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 广告位分配绑定（自动投放用）。 */
@Mapper
public interface AdSlotAssignmentMapper extends BaseMapper<AdSlotAssignment> {

    /** 某广告在某站点上的绑定（唯一键决定最多一条）。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE ad_id = #{adId} AND media_site_id = #{mediaSiteId} LIMIT 1")
    AdSlotAssignment selectByAdAndSite(@Param("adId") Long adId, @Param("mediaSiteId") Long mediaSiteId);

    /** 某站点的全部绑定（判断「已在本站占位」用）。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE media_site_id = #{mediaSiteId}")
    List<AdSlotAssignment> selectBySite(@Param("mediaSiteId") Long mediaSiteId);

    /** 某广告的全部绑定（跨站占位）。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE ad_id = #{adId} ORDER BY id")
    List<AdSlotAssignment> selectByAd(@Param("adId") Long adId);

    /**
     * 已在同一站点「其它」广告位占位的广告 ID。
     * 按位批量取一次，避免逐条查询。
     */
    @Select("SELECT ad_id FROM ad_slot_assignment WHERE media_site_id = #{mediaSiteId} "
            + "AND slot_code <> #{slotCode}")
    List<Long> selectOccupiedElsewhereIds(@Param("mediaSiteId") Long mediaSiteId,
                                          @Param("slotCode") String slotCode);

    /** 占用位：唯一键命中时更新广告位（同一条广告同站只留一行）。 */
    @Insert("INSERT INTO ad_slot_assignment (ad_id, media_site_id, slot_code, source, assigned_at) "
            + "VALUES (#{adId}, #{mediaSiteId}, #{slotCode}, #{source}, #{assignedAt}) "
            + "ON DUPLICATE KEY UPDATE slot_code = VALUES(slot_code), source = VALUES(source), "
            + "assigned_at = VALUES(assigned_at)")
    int upsert(AdSlotAssignment row);

    @Delete("DELETE FROM ad_slot_assignment WHERE ad_id = #{adId}")
    int deleteByAd(@Param("adId") Long adId);
}
