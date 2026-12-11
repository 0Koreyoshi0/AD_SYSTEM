package com.adput.mall.auth;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface MerchantMapper extends BaseMapper<Merchant> {

    @Select("SELECT * FROM merchant WHERE username = #{username} LIMIT 1")
    Merchant selectByUsername(@Param("username") String username);

    @Update("UPDATE merchant SET platform_uid = #{uid} WHERE id = #{id}")
    int updatePlatformUid(@Param("id") Long id, @Param("uid") String uid);
}
