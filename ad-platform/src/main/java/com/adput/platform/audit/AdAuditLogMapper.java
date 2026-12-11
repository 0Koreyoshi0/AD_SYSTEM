package com.adput.platform.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdAuditLogMapper extends BaseMapper<AdAuditLog> {

    @Select("SELECT * FROM ad_audit_log WHERE ad_id = #{adId} ORDER BY id ASC")
    List<AdAuditLog> selectByAdId(@Param("adId") Long adId);
}
