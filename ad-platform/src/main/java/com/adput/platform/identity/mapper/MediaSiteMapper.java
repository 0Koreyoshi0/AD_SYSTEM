package com.adput.platform.identity.mapper;

import com.adput.platform.identity.model.MediaSite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MediaSiteMapper extends BaseMapper<MediaSite> {

    @Select("SELECT * FROM media_site WHERE site_code = #{siteCode} LIMIT 1")
    MediaSite selectBySiteCode(@Param("siteCode") String siteCode);

    /** 某会员名下的媒体站点（媒体工作台按 member_id 限定范围）。 */
    @Select("SELECT * FROM media_site WHERE member_id = #{memberId} ORDER BY id")
    List<MediaSite> selectByMemberId(@Param("memberId") Long memberId);
}
