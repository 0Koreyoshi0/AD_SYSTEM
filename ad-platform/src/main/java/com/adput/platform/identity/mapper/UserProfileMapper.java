package com.adput.platform.identity.mapper;

import com.adput.platform.identity.model.UserProfile;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserProfileMapper extends BaseMapper<UserProfile> {

    @Select("SELECT * FROM user_profile WHERE source_site = #{siteCode} AND local_user_id = #{localUserId} LIMIT 1")
    UserProfile selectBySiteAndLocal(@Param("siteCode") String siteCode, @Param("localUserId") String localUserId);

    @Select("SELECT * FROM user_profile WHERE uid = #{uid} LIMIT 1")
    UserProfile selectByUid(@Param("uid") String uid);

    @Select("SELECT COALESCE(MAX(CAST(SUBSTRING(uid, 2) AS UNSIGNED)), 100000) FROM user_profile")
    long selectMaxUidNumber();
}
