package com.adput.platform.audit;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.AdStatus;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 广告审核：AUDITING → ONLINE / REJECTED，每次审核留痕。
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AdMapper adMapper;
    private final AdAuditLogMapper adAuditLogMapper;

    public AuditService(AdMapper adMapper, AdAuditLogMapper adAuditLogMapper) {
        this.adMapper = adMapper;
        this.adAuditLogMapper = adAuditLogMapper;
    }

    @Transactional
    public AuditResult audit(long adId, boolean pass, String reason, Long auditorId) {
        Ad ad = adMapper.selectById(adId);
        if (ad == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告不存在：" + adId);
        }
        AdStatus current = AdStatus.valueOf(ad.getStatus());
        if (current != AdStatus.AUDITING) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有审核中的广告可以审核，当前状态：" + current);
        }
        if (!pass && (reason == null || reason.isBlank())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回必须填写理由");
        }

        AdStatus target = pass ? AdStatus.ONLINE : AdStatus.REJECTED;
        if (!current.canTransitionTo(target)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "非法状态流转：" + current + " → " + target);
        }

        LocalDateTime now = LocalDateTime.now();
        Ad patch = new Ad();
        patch.setId(adId);
        patch.setStatus(target.name());
        patch.setRejectReason(pass ? null : reason.trim());
        patch.setAuditBy(auditorId);
        patch.setAuditAt(now);
        patch.setVersion(ad.getVersion() == null ? 1 : ad.getVersion() + 1);
        adMapper.updateById(patch);

        AdAuditLog auditLog = new AdAuditLog();
        auditLog.setAdId(adId);
        auditLog.setAuditorId(auditorId == null ? 0L : auditorId);
        auditLog.setAction(pass ? "PASS" : "REJECT");
        auditLog.setReason(reason);
        auditLog.setCreatedAt(now);
        adAuditLogMapper.insert(auditLog);

        log.info("广告审核 adId={} action={} status={} auditorId={} reason={}",
                adId, pass ? "PASS" : "REJECT", target.name(), auditorId, pass ? "" : reason);
        return new AuditResult(adId, target.name(), now);
    }

    /** 审核结果。 */
    public record AuditResult(long adId, String status, LocalDateTime auditAt) {
    }
}
