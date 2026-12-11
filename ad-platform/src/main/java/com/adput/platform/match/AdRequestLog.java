package com.adput.platform.match;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 广告请求日志（ad_platform.ad_request_log）：每次投放请求留痕，便于对账与排障。 */
@TableName("ad_request_log")
public class AdRequestLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String requestId;
    private String slotCode;
    private String uid;
    private Integer candidateCnt;
    private String returnedIds;
    private Integer costMs;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getSlotCode() { return slotCode; }
    public void setSlotCode(String slotCode) { this.slotCode = slotCode; }
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public Integer getCandidateCnt() { return candidateCnt; }
    public void setCandidateCnt(Integer candidateCnt) { this.candidateCnt = candidateCnt; }
    public String getReturnedIds() { return returnedIds; }
    public void setReturnedIds(String returnedIds) { this.returnedIds = returnedIds; }
    public Integer getCostMs() { return costMs; }
    public void setCostMs(Integer costMs) { this.costMs = costMs; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
