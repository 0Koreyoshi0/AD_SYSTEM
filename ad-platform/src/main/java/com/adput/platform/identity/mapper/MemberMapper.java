package com.adput.platform.identity.mapper;

import com.adput.platform.identity.model.Member;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MemberMapper extends BaseMapper<Member> {

    @Select("SELECT * FROM member WHERE member_code = #{memberCode} LIMIT 1")
    Member selectByMemberCode(@Param("memberCode") String memberCode);
}
