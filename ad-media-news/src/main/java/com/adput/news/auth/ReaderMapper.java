package com.adput.news.auth;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ReaderMapper extends BaseMapper<Reader> {

    @Select("SELECT * FROM reader WHERE username = #{username} LIMIT 1")
    Reader selectByUsername(@Param("username") String username);

    @Update("UPDATE reader SET platform_uid = #{uid} WHERE id = #{id}")
    int updatePlatformUid(@Param("id") Long id, @Param("uid") String uid);

    @Update("UPDATE reader SET platform_uid = #{uid}, bound_uid = #{uid} WHERE id = #{id}")
    int bindUid(@Param("id") Long id, @Param("uid") String uid);
}
