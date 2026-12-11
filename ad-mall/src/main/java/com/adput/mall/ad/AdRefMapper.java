package com.adput.mall.ad;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdRefMapper extends BaseMapper<AdRef> {

    @Select("SELECT * FROM ad_ref WHERE merchant_id = #{merchantId} AND id = #{id} LIMIT 1")
    AdRef selectOwned(@Param("merchantId") Long merchantId, @Param("id") Long id);
}
