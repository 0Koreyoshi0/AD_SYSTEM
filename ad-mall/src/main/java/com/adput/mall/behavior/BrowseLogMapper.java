package com.adput.mall.behavior;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface BrowseLogMapper extends BaseMapper<BrowseLog> {

    @Update("UPDATE browse_log SET reported = 1, last_try_at = NOW() WHERE id = #{id}")
    int markReported(@Param("id") Long id);

    @Update("UPDATE browse_log SET retry_count = retry_count + 1, last_try_at = NOW() WHERE id = #{id}")
    int incrementRetry(@Param("id") Long id);

    @Update("UPDATE browse_log SET reported = 2, last_try_at = NOW() WHERE id = #{id}")
    int markAbandoned(@Param("id") Long id);

    /** 待重试：未上报、重试次数未满 5、创建已超过 1 分钟。 */
    @Select("SELECT * FROM browse_log WHERE reported = 0 AND retry_count < 5 "
            + "AND created_at < DATE_SUB(NOW(), INTERVAL 1 MINUTE) ORDER BY id LIMIT 50")
    List<BrowseLog> selectDueForRetry();
}
