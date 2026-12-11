package com.adput.platform.ad.mapper;

import com.adput.platform.ad.model.Ad;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdMapper extends BaseMapper<Ad> {

    /** 召回：在线且处于投放时段的候选广告。 */
    @Select("SELECT * FROM advertiser_ad WHERE status = 'ONLINE' "
            + "AND schedule_start <= #{now} AND schedule_end >= #{now} AND budget_remaining > 0 LIMIT 500")
    List<Ad> selectOnlineCandidates(@Param("now") LocalDateTime now);

    /** 扣预算：原子操作，余额不足时影响行数为 0（方案 §4.6 防超投）。 */
    @Update("UPDATE advertiser_ad SET budget_remaining = budget_remaining - #{amount}, version = version + 1 "
            + "WHERE id = #{id} AND budget_remaining >= #{amount}")
    int deductBudget(@Param("id") Long id, @Param("amount") BigDecimal amount);
}
