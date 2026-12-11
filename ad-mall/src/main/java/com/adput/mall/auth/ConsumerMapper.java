package com.adput.mall.auth;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ConsumerMapper extends BaseMapper<Consumer> {

    @Select("SELECT * FROM consumer WHERE username = #{username} LIMIT 1")
    Consumer selectByUsername(@Param("username") String username);

    @Update("UPDATE consumer SET platform_uid = #{uid} WHERE id = #{id}")
    int updatePlatformUid(@Param("id") Long id, @Param("uid") String uid);
}
