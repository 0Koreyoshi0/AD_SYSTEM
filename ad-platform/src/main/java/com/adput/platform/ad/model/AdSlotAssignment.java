package com.adput.platform.ad.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 广告位现场分配绑定（ad_platform.ad_slot_assignment）。
 *
 * <p>只记录「自动投放」的广告：广告主没选投放位（{@code slot_codes} 为空）时，
 * 平台在媒体站请求时现场给它分一个位，并把 (广告, 站点) → 广告位记在这里。
 * 唯一键 (ad_id, media_site_id) 保证「同一条广告在同一个站点最多只占一个广告位」。</p>
 */
@TableName("ad_slot_assignment")
public class AdSlotAssignment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long adId;
    private Long mediaSiteId;
    private String slotCode;
    private String source;
    private LocalDateTime assignedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAdId() { return adId; }
    public void setAdId(Long adId) { this.adId = adId; }
    public Long getMediaSiteId() { return mediaSiteId; }
    public void setMediaSiteId(Long mediaSiteId) { this.mediaSiteId = mediaSiteId; }
    public String getSlotCode() { return slotCode; }
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
}
