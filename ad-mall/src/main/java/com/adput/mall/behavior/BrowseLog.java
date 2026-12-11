package com.adput.mall.behavior;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 本地浏览日志（ad_mall.browse_log）。{@code reported}: 0 待上报 / 1 已上报 / 2 放弃。
 */
@TableName("browse_log")
public class BrowseLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long consumerId;
    private String platformUid;
    private Long productId;
    private Long categoryId;
    private String keywords;
    private Integer staySeconds;
    private Integer reported;
    private Integer retryCount;
    private LocalDateTime lastTryAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getConsumerId() { return consumerId; }
    public void setConsumerId(Long consumerId) { this.consumerId = consumerId; }
    public String getPlatformUid() { return platformUid; }
    public void setPlatformUid(String platformUid) { this.platformUid = platformUid; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getKeywords() { return keywords; }
    public void setKeywords(String keywords) { this.keywords = keywords; }
    public Integer getStaySeconds() { return staySeconds; }
    public void setStaySeconds(Integer staySeconds) { this.staySeconds = staySeconds; }
    public Integer getReported() { return reported; }
    public void setReported(Integer reported) { this.reported = reported; }
    public Integer getRetryCount() { return retryCount; }
    public void setRetryCount(Integer retryCount) { this.retryCount = retryCount; }
    public LocalDateTime getLastTryAt() { return lastTryAt; }
    public void setLastTryAt(LocalDateTime lastTryAt) { this.lastTryAt = lastTryAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
