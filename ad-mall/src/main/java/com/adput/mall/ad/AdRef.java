package com.adput.mall.ad;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 本地广告引用（ad_mall.ad_ref）：只存平台广告 ID 与状态快照，真正的广告数据在平台。 */
@TableName("ad_ref")
public class AdRef {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long merchantId;
    private Long platformAdId;
    private String title;
    private String status;
    private String rejectReason;
    private LocalDateTime auditAt;
    private LocalDateTime syncedAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMerchantId() { return merchantId; }
    public void setMerchantId(Long merchantId) { this.merchantId = merchantId; }
    public Long getPlatformAdId() { return platformAdId; }
    public void setPlatformAdId(Long platformAdId) { this.platformAdId = platformAdId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public LocalDateTime getAuditAt() { return auditAt; }
    public void setAuditAt(LocalDateTime auditAt) { this.auditAt = auditAt; }
    public LocalDateTime getSyncedAt() { return syncedAt; }
    public void setSyncedAt(LocalDateTime syncedAt) { this.syncedAt = syncedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
