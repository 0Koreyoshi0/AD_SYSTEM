package com.adput.platform.identity.mapper;

import com.adput.platform.identity.model.MediaSite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MediaSiteMapper extends BaseMapper<MediaSite> {

    @Select("SELECT * FROM media_site WHERE site_code = #{siteCode} LIMIT 1")
    MediaSite selectBySiteCode(@Param("siteCode") String siteCode);
}
