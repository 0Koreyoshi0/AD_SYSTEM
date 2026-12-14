package com.adput.platform.publisher;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 媒体维度统计（v1.1 API-PB3）：按广告位 + 日期聚合事件，并算未填充率。 */
@Mapper
public interface PublisherMapper {

    /** 分位分日效果：ad_event 里有 slot_id 与 site_code，能精确到广告位。 */
    @Select("SELECT s.slot_code AS slot_code, DATE(e.occurred_at) AS stat_date, "
            + "SUM(CASE WHEN e.event_type = 'IMPRESSION' THEN 1 ELSE 0 END) AS impressions, "
            + "SUM(CASE WHEN e.event_type = 'CLICK' THEN 1 ELSE 0 END) AS clicks "
            + "FROM ad_event e JOIN ad_slot s ON s.id = e.slot_id "
            + "WHERE s.media_site_id = #{mediaSiteId} AND e.occurred_at >= #{from} AND e.occurred_at < #{to} "
            + "GROUP BY s.slot_code, DATE(e.occurred_at)")
    List<SlotDayRow> eventBySlotDay(@Param("mediaSiteId") long mediaSiteId,
                                    @Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to);

    /** 分位分日请求：requests 总请求数，unfilled 为 returned_cnt=0 的请求数。 */
    @Select("SELECT l.slot_code AS slot_code, DATE(l.created_at) AS stat_date, "
            + "COUNT(*) AS requests, "
            + "SUM(CASE WHEN l.returned_cnt = 0 THEN 1 ELSE 0 END) AS unfilled "
            + "FROM ad_request_log l JOIN ad_slot s ON s.slot_code = l.slot_code "
            + "WHERE s.media_site_id = #{mediaSiteId} AND l.created_at >= #{from} AND l.created_at < #{to} "
            + "GROUP BY l.slot_code, DATE(l.created_at)")
    List<RequestDayRow> requestBySlotDay(@Param("mediaSiteId") long mediaSiteId,
                                         @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to);

    /** 广告位分日效果行。 */
    class SlotDayRow {
        private String slotCode;
        private LocalDate statDate;
        private Long impressions;
        private Long clicks;

        public String getSlotCode() { return slotCode; }
        public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
        public LocalDate getStatDate() { return statDate; }
        public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
        public Long getImpressions() { return impressions; }
        public void setImpressions(Long impressions) { this.impressions = impressions; }
        public Long getClicks() { return clicks; }
        public void setClicks(Long clicks) { this.clicks = clicks; }
    }

    /** 广告位分日请求行。 */
    class RequestDayRow {
        private String slotCode;
        private LocalDate statDate;
        private Long requests;
        private Long unfilled;

        public String getSlotCode() { return slotCode; }
        public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
        public LocalDate getStatDate() { return statDate; }
        public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
        public Long getRequests() { return requests; }
        public void setRequests(Long requests) { this.requests = requests; }
        public Long getUnfilled() { return unfilled; }
        public void setUnfilled(Long unfilled) { this.unfilled = unfilled; }
    }
}
