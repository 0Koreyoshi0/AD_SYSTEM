package com.adput.platform.interest.mapper;

import com.adput.platform.interest.model.UserInterest;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserInterestMapper extends BaseMapper<UserInterest> {

    @Select("SELECT * FROM user_interest WHERE uid = #{uid} AND tag_type = #{tagType} AND tag_value = #{tagValue} LIMIT 1")
    UserInterest selectByUidTag(@Param("uid") String uid, @Param("tagType") String tagType,
                                @Param("tagValue") String tagValue);

    @Insert("INSERT INTO user_interest (uid, tag_type, tag_value, weight, last_active_at) "
            + "VALUES (#{uid}, #{tagType}, #{tagValue}, #{weight}, #{lastActiveAt}) "
            + "ON DUPLICATE KEY UPDATE weight = #{weight}, last_active_at = #{lastActiveAt}")
    int upsert(@Param("uid") String uid, @Param("tagType") String tagType, @Param("tagValue") String tagValue,
               @Param("weight") BigDecimal weight, @Param("lastActiveAt") LocalDateTime lastActiveAt);

    @Delete("DELETE FROM user_interest WHERE uid = #{uid} AND tag_type = #{tagType} AND tag_value = #{tagValue}")
    int deleteByUidTag(@Param("uid") String uid, @Param("tagType") String tagType, @Param("tagValue") String tagValue);

    @Select("SELECT * FROM user_interest WHERE uid = #{uid} ORDER BY weight DESC, id ASC LIMIT #{limit}")
    List<UserInterest> selectTopByUid(@Param("uid") String uid, @Param("limit") int limit);
}
