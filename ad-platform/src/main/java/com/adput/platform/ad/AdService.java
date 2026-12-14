package com.adput.platform.ad;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.AdStatus;
import com.adput.common.constant.BillingType;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.dto.AdTarget;
import com.adput.common.dto.PageView;
import com.adput.common.exception.BizException;
import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 广告主业务：提交（进审核）、下线（状态机校验）、分页查询。
 */
@Service
public class AdService {

    private static final BigDecimal MIN_BUDGET = new BigDecimal("10");
    private static final Set<String> CREATIVE_TYPES = Set.of("IMAGE", "VIDEO");

    private final AdMapper adMapper;

    public AdService(AdMapper adMapper) {
        this.adMapper = adMapper;
    }

    public AdSubmitResult submit(AdSubmitRequest request, AdOwner owner) {
        validate(request);
        if (request.adId() != null) {
            return resubmit(request, owner);
        }
        Ad ad = new Ad();
        ad.setMemberId(owner.memberId());
        ad.setAdvertiserId(owner.advertiserId());
        ad.setTitle(request.title().trim());
        ad.setDescription(request.description());
        ad.setCreativeType(request.creativeType().trim().toUpperCase());
        ad.setCreativeUrl(request.creativeUrl().trim());
        ad.setLandingUrl(request.landingUrl().trim());
        ad.setBillingType(request.billingType().trim().toUpperCase());
        ad.setBidPrice(request.bidPrice());
        ad.setBudgetTotal(request.budgetTotal());
        ad.setBudgetRemaining(request.budgetTotal());
        ad.setScheduleStart(request.scheduleStart());
        ad.setScheduleEnd(request.scheduleEnd());
        ad.setTargetJson(targetJsonOf(request.target()));
        ad.setStatus(AdStatus.AUDITING.name());
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return new AdSubmitResult(ad.getId(), ad.getStatus());
    }

    /**
     * 重投：只有 REJECTED / OFFLINE 可以再次送审，且必须至少改动一项实质内容。
     * 已消耗的金额不会被重投「充值」掉。
     */
    private AdSubmitResult resubmit(AdSubmitRequest request, AdOwner owner) {
        Ad existing = get(request.adId());
        if (!owner.memberId().equals(existing.getMemberId())) {
            throw new BizException(ErrorCode.NO_PERMISSION, "该广告不属于当前站点会员，不能重投");
        }
        AdStatus current = AdStatus.valueOf(existing.getStatus());
        if (current != AdStatus.REJECTED && current != AdStatus.OFFLINE) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有已驳回或已下线的广告可以重投，当前状态：" + current);
        }
        if (!current.canTransitionTo(AdStatus.AUDITING)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "非法状态流转：" + current + " → AUDITING");
        }
        boolean changed = !existing.getCreativeUrl().equals(request.creativeUrl().trim())
                || !sameTarget(request.target(), TargetParser.parse(existing.getTargetJson()))
                || existing.getBidPrice().compareTo(request.bidPrice()) != 0
                || existing.getBudgetTotal().compareTo(request.budgetTotal()) != 0;
        if (!changed) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "重投必须至少修改创意、定向、出价或预算之一");
        }

        BigDecimal spent = existing.getBudgetTotal().subtract(existing.getBudgetRemaining());
        BigDecimal remaining = request.budgetTotal().subtract(spent);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }

        Ad patch = new Ad();
        patch.setId(existing.getId());
        patch.setTitle(request.title().trim());
        patch.setDescription(request.description());
        patch.setCreativeType(request.creativeType().trim().toUpperCase());
        patch.setCreativeUrl(request.creativeUrl().trim());
        patch.setLandingUrl(request.landingUrl().trim());
        patch.setBillingType(request.billingType().trim().toUpperCase());
        patch.setBidPrice(request.bidPrice());
        patch.setBudgetTotal(request.budgetTotal());
        patch.setBudgetRemaining(remaining);
        patch.setScheduleStart(request.scheduleStart());
        patch.setScheduleEnd(request.scheduleEnd());
        patch.setTargetJson(TargetParser.toJson(request.target()));
        patch.setStatus(AdStatus.AUDITING.name());
        patch.setRejectReason("");
        patch.setVersion(existing.getVersion() == null ? 1 : existing.getVersion() + 1);
        adMapper.updateById(patch);
        return new AdSubmitResult(existing.getId(), AdStatus.AUDITING.name());
    }

    public String offline(long adId, Long operatorId) {        Ad ad = get(adId);
        AdStatus current = AdStatus.valueOf(ad.getStatus());
        if (!current.canTransitionTo(AdStatus.OFFLINE)) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前状态 " + current + " 不能下线（只有 ONLINE 可以下线）");
        }
        Ad patch = new Ad();
        patch.setId(adId);
        patch.setStatus(AdStatus.OFFLINE.name());
        patch.setVersion(ad.getVersion() == null ? 1 : ad.getVersion() + 1);
        adMapper.updateById(patch);
        return AdStatus.OFFLINE.name();
    }

    public Ad get(long adId) {
        Ad ad = adMapper.selectById(adId);
        if (ad == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告不存在：" + adId);
        }
        return ad;
    }

    public PageView<Ad> page(String status, Long memberId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        QueryWrapper<Ad> wrapper = new QueryWrapper<>();
        if (status != null && !status.isBlank()) {
            wrapper.eq("status", status.trim().toUpperCase());
        }
        if (memberId != null) {
            wrapper.eq("member_id", memberId);
        }
        wrapper.orderByDesc("id").last("LIMIT " + safeSize + " OFFSET " + ((long) (safePage - 1) * safeSize));
        List<Ad> rows = adMapper.selectList(wrapper);

        QueryWrapper<Ad> countWrapper = new QueryWrapper<>();
        if (status != null && !status.isBlank()) {
            countWrapper.eq("status", status.trim().toUpperCase());
        }
        if (memberId != null) {
            countWrapper.eq("member_id", memberId);
        }
        return new PageView<>(rows, adMapper.selectCount(countWrapper), safePage, safeSize);
    }

    /** 召回在线候选广告（T11 竞价使用）。 */
    public List<Ad> onlineCandidates(LocalDateTime now) {
        return adMapper.selectOnlineCandidates(now).stream()
                .filter(ad -> ad.getStatus() != null)
                .collect(Collectors.toList());
    }

    private void validate(AdSubmitRequest request) {
        if (request == null) {
            throw new BizException(ErrorCode.BIZ_RULE, "请求体不能为空");
        }
        if (isBlank(request.title())) {
            throw new BizException(ErrorCode.BIZ_RULE, "标题不能为空");
        }
        if (isBlank(request.creativeType()) || !CREATIVE_TYPES.contains(request.creativeType().trim().toUpperCase())) {
            throw new BizException(ErrorCode.BIZ_RULE, "creativeType 只能是 IMAGE 或 VIDEO");
        }
        if (isBlank(request.billingType())) {
            throw new BizException(ErrorCode.BIZ_RULE, "billingType 不能为空");
        }
        BillingType.valueOf(request.billingType().trim().toUpperCase());
        if (request.bidPrice() == null || request.bidPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "出价必须大于 0");
        }
        if (request.budgetTotal() == null || request.budgetTotal().compareTo(MIN_BUDGET) < 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "预算不得低于 " + MIN_BUDGET + " 元");
        }
        if (request.scheduleStart() == null || request.scheduleEnd() == null) {
            throw new BizException(ErrorCode.BIZ_RULE, "投放起止时间不能为空");
        }
        if (!request.scheduleEnd().isAfter(request.scheduleStart())) {
            throw new BizException(ErrorCode.BIZ_RULE, "投放结束时间必须晚于开始时间");
        }
        requireHttpUrl(request.creativeUrl(), "creativeUrl");
        requireHttpUrl(request.landingUrl(), "landingUrl");
    }

    /** v1.1：定向可以为空（提交只管素材/出价/预算/排期），空定向落库为 NULL。 */
    private static String targetJsonOf(AdTarget target) {
        return target == null || target.isEmpty() ? null : TargetParser.toJson(target);
    }

    private static boolean sameTarget(AdTarget left, AdTarget right) {
        if (left == null || left.isEmpty()) {
            return right == null || right.isEmpty();
        }
        return left.equals(right);
    }

    /** 只接受 http/https，挡掉 javascript:/data: 这类 XSS 载体。 */
    private void requireHttpUrl(String url, String field) {
        if (isBlank(url)) {
            throw new BizException(ErrorCode.BIZ_RULE, field + " 不能为空");
        }
        String scheme;
        try {
            scheme = URI.create(url.trim()).getScheme();
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.BIZ_RULE, field + " 不是合法 URL");
        }
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new BizException(ErrorCode.BIZ_RULE, field + " 只允许 http/https");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
