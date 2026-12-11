package com.adput.platform.identity.mapper;

import com.adput.platform.identity.model.ApiNonce;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ApiNonceMapper extends BaseMapper<ApiNonce> {

    /** 清理过期的 nonce，保持表很小（时间窗之外的记录已无防重放意义）。 */
    @Delete("DELETE FROM api_nonce WHERE ts < #{beforeTs}")
    int deleteBefore(@Param("beforeTs") long beforeTs);
}
