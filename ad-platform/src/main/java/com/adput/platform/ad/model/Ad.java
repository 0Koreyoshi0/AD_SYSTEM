package com.adput.platform.ad.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 广告（ad_platform.advertiser_ad）。金额一律 DECIMAL。 */
@TableName("advertiser_ad")
public class Ad {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long memberId;
    private Long advertiserId;
    private String title;
    private String description;
    private String creativeType;
    private String creativeUrl;
    private String landingUrl;
    private String billingType;
    private BigDecimal bidPrice;
    private BigDecimal budgetTotal;
    private BigDecimal budgetRemaining;
    private LocalDateTime scheduleStart;
    private LocalDateTime scheduleEnd;
    private String targetJson;
    private String slotCodes;
    private LocalDateTime placementAt;
    private Long placementBy;
    private String status;
    private String rejectReason;
    private Long auditBy;
    private LocalDateTime auditAt;
    private Long impressions;
    private Long clicks;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMemberId() { return memberId; }
    public void setMemberId(Long memberId) { this.memberId = memberId; }
    public Long getAdvertiserId() { return advertiserId; }
    public void setAdvertiserId(Long advertiserId) { this.advertiserId = advertiserId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCreativeType() { return creativeType; }
    public void setCreativeType(String creativeType) { this.creativeType = creativeType; }
    public String getCreativeUrl() { return creativeUrl; }
    public void setCreativeUrl(String creativeUrl) { this.creativeUrl = creativeUrl; }
    public String getLandingUrl() { return landingUrl; }
    public void setLandingUrl(String landingUrl) { this.landingUrl = landingUrl; }
    public String getBillingType() { return billingType; }
    public void setBillingType(String billingType) { this.billingType = billingType; }
    public BigDecimal getBidPrice() { return bidPrice; }
    public void setBidPrice(BigDecimal bidPrice) { this.bidPrice = bidPrice; }
    public BigDecimal getBudgetTotal() { return budgetTotal; }
    public void setBudgetTotal(BigDecimal budgetTotal) { this.budgetTotal = budgetTotal; }
    public BigDecimal getBudgetRemaining() { return budgetRemaining; }
    public void setBudgetRemaining(BigDecimal budgetRemaining) { this.budgetRemaining = budgetRemaining; }
    public LocalDateTime getScheduleStart() { return scheduleStart; }
    public void setScheduleStart(LocalDateTime scheduleStart) { this.scheduleStart = scheduleStart; }
    public LocalDateTime getScheduleEnd() { return scheduleEnd; }
    public void setScheduleEnd(LocalDateTime scheduleEnd) { this.scheduleEnd = scheduleEnd; }
    public String getTargetJson() { return targetJson; }
    public void setTargetJson(String targetJson) { this.targetJson = targetJson; }
    public String getSlotCodes() { return slotCodes; }
    public void setSlotCodes(String slotCodes) { this.slotCodes = slotCodes; }
    public LocalDateTime getPlacementAt() { return placementAt; }
    public void setPlacementAt(LocalDateTime placementAt) { this.placementAt = placementAt; }
    public Long getPlacementBy() { return placementBy; }
    public void setPlacementBy(Long placementBy) { this.placementBy = placementBy; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public Long getAuditBy() { return auditBy; }
    public void setAuditBy(Long auditBy) { this.auditBy = auditBy; }
    public LocalDateTime getAuditAt() { return auditAt; }
    public void setAuditAt(LocalDateTime auditAt) { this.auditAt = auditAt; }
    public Long getImpressions() { return impressions; }
    public void setImpressions(Long impressions) { this.impressions = impressions; }
    public Long getClicks() { return clicks; }
    public void setClicks(Long clicks) { this.clicks = clicks; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
