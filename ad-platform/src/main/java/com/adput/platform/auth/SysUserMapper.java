package com.adput.platform.auth;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("SELECT * FROM sys_user WHERE username = #{username} LIMIT 1")
    SysUser selectByUsername(@Param("username") String username);

    /** 取某会员下启用的广告主账号（提交时用来给广告盖章归属）。 */
    @Select("SELECT * FROM sys_user WHERE member_id = #{memberId} AND role = 'ADVERTISER' "
            + "AND status = 1 ORDER BY id LIMIT 1")
    SysUser selectActiveAdvertiserByMember(@Param("memberId") Long memberId);

    @Update("UPDATE sys_user SET last_login_at = #{at} WHERE id = #{id}")
    int updateLastLogin(@Param("id") Long id, @Param("at") LocalDateTime at);
}
