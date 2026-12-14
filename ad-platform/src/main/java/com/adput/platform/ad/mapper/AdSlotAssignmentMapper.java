package com.adput.platform.ad.mapper;

import com.adput.platform.ad.model.AdSlotAssignment;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 广告位分配绑定（自动投放用，按「用户 + 广告 + 站点」唯一）。 */
@Mapper
public interface AdSlotAssignmentMapper extends BaseMapper<AdSlotAssignment> {

    /** 某用户在某广告上的绑定。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE uid = #{uid} AND ad_id = #{adId} LIMIT 1")
    AdSlotAssignment selectByUidAndAd(@Param("uid") String uid, @Param("adId") Long adId);

    /** 某用户在某个站点的全部有效绑定。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE uid = #{uid} AND media_site_id = #{mediaSiteId} "
            + "AND expire_at > #{now} ORDER BY id")
    List<AdSlotAssignment> selectByUidAndSite(@Param("uid") String uid,
                                              @Param("mediaSiteId") Long mediaSiteId,
                                              @Param("now") LocalDateTime now);

    /** 某广告的全部绑定（跨站占位，排查用）。 */
    @Select("SELECT * FROM ad_slot_assignment WHERE ad_id = #{adId} ORDER BY id")
    List<AdSlotAssignment> selectByAd(@Param("adId") Long adId);

    /**
     * 该用户已在同一站点「其它」广告位占位的广告 ID（只算未过期的）。
     * 按位批量取一次，避免逐条查询。
     */
    @Select("SELECT ad_id FROM ad_slot_assignment WHERE uid = #{uid} AND media_site_id = #{mediaSiteId} "
            + "AND slot_code <> #{slotCode} AND expire_at > #{now}")
    List<Long> selectOccupiedElsewhereIds(@Param("uid") String uid,
                                          @Param("mediaSiteId") Long mediaSiteId,
                                          @Param("slotCode") String slotCode,
                                          @Param("now") LocalDateTime now);

    /** 占用位：唯一键 (uid, ad_id, media_site_id) 命中时更新广告位与过期时间。 */
    @Insert("INSERT INTO ad_slot_assignment (uid, ad_id, media_site_id, slot_code, source, assigned_at, expire_at) "
            + "VALUES (#{uid}, #{adId}, #{mediaSiteId}, #{slotCode}, #{source}, #{assignedAt}, #{expireAt}) "
            + "ON DUPLICATE KEY UPDATE slot_code = VALUES(slot_code), source = VALUES(source), "
            + "assigned_at = VALUES(assigned_at), expire_at = VALUES(expire_at)")
    int upsert(AdSlotAssignment row);

    @Delete("DELETE FROM ad_slot_assignment WHERE ad_id = #{adId}")
    int deleteByAd(@Param("adId") Long adId);

    /** 行为上报后清掉该用户的绑定：下一次请求按最新画像重新决策。 */
    @Delete("DELETE FROM ad_slot_assignment WHERE uid = #{uid}")
    int deleteByUid(@Param("uid") String uid);

    /** 清理过期绑定。 */
    @Delete("DELETE FROM ad_slot_assignment WHERE expire_at <= #{now}")
    int deleteExpired(@Param("now") LocalDateTime now);
}