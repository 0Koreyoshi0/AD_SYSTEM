package com.adput.video.event;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface LocalEventMapper extends BaseMapper<LocalEvent> {

    @Select("SELECT * FROM event_local WHERE synced = 0 ORDER BY id LIMIT #{limit}")
    List<LocalEvent> selectUnsynced(@Param("limit") int limit);

    @Update("UPDATE event_local SET synced = 1 WHERE id = #{id}")
    int markSynced(@Param("id") Long id);
}
