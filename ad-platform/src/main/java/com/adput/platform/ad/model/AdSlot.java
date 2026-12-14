package com.adput.platform.ad.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 广告位（ad_platform.ad_slot），由媒体站注册。 */
@TableName("ad_slot")
public class AdSlot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long mediaSiteId;
    private String slotCode;
    private String slotName;
    private String pageType;
    private String form;
    private Integer width;
    private Integer height;
    private String billingDefault;
    private Integer capacity;
    private BigDecimal floorPrice;
    private Integer status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMediaSiteId() { return mediaSiteId; }
    public void setMediaSiteId(Long mediaSiteId) { this.mediaSiteId = mediaSiteId; }
    public String getSlotCode() { return slotCode; }
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
    public String getSlotName() { return slotName; }
    public void setSlotName(String slotName) { this.slotName = slotName; }
    public String getPageType() { return pageType; }
    public void setPageType(String pageType) { this.pageType = pageType; }
    public String getForm() { return form; }
    public void setForm(String form) { this.form = form; }
    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }
    public Integer getHeight() { return height; }
    public void setHeight(Integer height) { this.height = height; }
    public String getBillingDefault() { return billingDefault; }
    public void setBillingDefault(String billingDefault) { this.billingDefault = billingDefault; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public BigDecimal getFloorPrice() { return floorPrice; }
    public void setFloorPrice(BigDecimal floorPrice) { this.floorPrice = floorPrice; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
