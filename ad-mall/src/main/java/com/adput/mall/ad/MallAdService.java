package com.adput.mall.ad;

import com.adput.common.api.ErrorCode;
import com.adput.common.dto.AdSubmitRequest;
import com.adput.common.dto.AdSubmitResult;
import com.adput.common.exception.BizException;
import com.adput.mall.auth.MallLoginUser;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 电商站的投放入口：表单 → 平台 API（站点不存广告数据，只存引用）。
 *
 * <p>前端校验镜像平台规则，避免用户填完一半才被平台拒绝；但最终裁决仍在平台。</p>
 *
 * <p>v1.1 方案A：广告生命周期归电商站——本类负责提交、展示审核结果（状态/驳回理由/审核时间）、
 * 以及已驳回/已下线广告的重新送审；投放应答配置（投放位/定向）与暂停投放归平台的广告主工作台。</p>
 */
@Service
public class MallAdService {

    private static final Logger log = LoggerFactory.getLogger(MallAdService.class);
    private static final BigDecimal MIN_BUDGET = new BigDecimal("10");

    private final AdRefMapper adRefMapper;
    private final PlatformAdClient platformAdClient;

    public MallAdService(AdRefMapper adRefMapper, PlatformAdClient platformAdClient) {
        this.adRefMapper = adRefMapper;
        this.platformAdClient = platformAdClient;
    }

    /** 提交新广告；带 adId 时表示对已驳回/已下线广告重新送审。 */
    public MallAdView create(MallLoginUser loginUser, AdSubmitRequest request) {
        validate(request);
        if (request.adId() != null) {
            return resubmit(loginUser, request);
        }
        AdSubmitResult result = platformAdClient.submit(request);
        AdRef ref = new AdRef();
        ref.setMerchantId(loginUser.userId());
        ref.setPlatformAdId(result.adId());
        ref.setTitle(request.title().trim());
        ref.setStatus(result.status());
        ref.setSyncedAt(LocalDateTime.now());
        adRefMapper.insert(ref);
        return toView(ref, false, null);
    }

    /**
     * 列表：平台可达则同步一次状态与审核结果，不可达就用本地缓存并标记 stale。
     * 投放参数（素材、出价、预算、排期、定向）不落库，由平台返回透传，供重投表单回填。
     */
    public List<MallAdView> list(MallLoginUser loginUser) {
        List<AdRef> refs = adRefMapper.selectList(
                new QueryWrapper<AdRef>().eq("merchant_id", loginUser.userId()).orderByDesc("id"));
        boolean stale = false;
        Map<Long, PlatformAdClient.PageViewItem> remote = new HashMap<>();
        try {
            platformAdClient.pageByOwnAds()
                    .forEach(item -> remote.put(item.id(), item));
        } catch (RuntimeException e) {
            stale = true;
            log.warn("平台广告状态同步失败，返回缓存：{}", e.toString());
        }

        List<MallAdView> views = new ArrayList<>();
        for (AdRef ref : refs) {
            PlatformAdClient.PageViewItem fresh = remote.get(ref.getPlatformAdId());
            if (fresh != null) {
                boolean changed = !Objects.equals(fresh.status(), ref.getStatus())
                        || !Objects.equals(fresh.rejectReason(), ref.getRejectReason())
                        || !Objects.equals(fresh.auditAt(), ref.getAuditAt());
                if (changed) {
                    ref.setStatus(fresh.status());
                    ref.setRejectReason(fresh.rejectReason());
                    ref.setAuditAt(fresh.auditAt());
                    ref.setSyncedAt(LocalDateTime.now());
                    adRefMapper.updateById(ref);
                }
            }
            views.add(toView(ref, stale, fresh));
        }
        return views;
    }

    /** 重投：只有已驳回/已下线的广告，且必须改动实质内容（由平台裁决），最终仍要再审。 */
    private MallAdView resubmit(MallLoginUser loginUser, AdSubmitRequest request) {
        AdRef ref = adRefMapper.selectOne(
                new QueryWrapper<AdRef>().eq("platform_ad_id", request.adId()));
        if (ref == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告不存在：" + request.adId());
        }
        if (!ref.getMerchantId().equals(loginUser.userId())) {
            throw new BizException(ErrorCode.NO_PERMISSION, "无权修改其他商家的广告");
        }
        AdSubmitResult result = platformAdClient.submit(request);
        ref.setTitle(request.title().trim());
        ref.setStatus(result.status());
        ref.setRejectReason("");
        ref.setSyncedAt(LocalDateTime.now());
        adRefMapper.updateById(ref);
        return toView(ref, false, null);
    }

    private MallAdView toView(AdRef ref, boolean stale, PlatformAdClient.PageViewItem detail) {
        return new MallAdView(ref.getId(), ref.getPlatformAdId(), ref.getTitle(), ref.getStatus(),
                ref.getRejectReason(), ref.getAuditAt(), ref.getSyncedAt(), stale, detail != null,
                detail == null ? null : detail.creativeType(),
                detail == null ? null : detail.creativeUrl(),
                detail == null ? null : detail.landingUrl(),
                detail == null ? null : detail.billingType(),
                detail == null ? null : detail.bidPrice(),
                detail == null ? null : detail.budgetTotal(),
                detail == null ? null : detail.budgetRemaining(),
                detail == null ? null : detail.scheduleStart(),
                detail == null ? null : detail.scheduleEnd(),
                detail == null ? null : detail.targetJson());
    }

    /** 越权访问返回 40301（记录存在但不属于你）。 */
    public AdRef requireOwned(MallLoginUser loginUser, long localId) {
        AdRef ref = adRefMapper.selectById(localId);
        if (ref == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "广告不存在：" + localId);
        }
        if (!ref.getMerchantId().equals(loginUser.userId())) {
            throw new BizException(ErrorCode.NO_PERMISSION, "无权查看其他商家的广告");
        }
        return ref;
    }

    private void validate(AdSubmitRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw new BizException(ErrorCode.BIZ_RULE, "标题不能为空");
        }
        if (request.budgetTotal() == null || request.budgetTotal().compareTo(MIN_BUDGET) < 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "预算不得低于 " + MIN_BUDGET + " 元");
        }
        requireHttpUrl(request.landingUrl());
        requireHttpUrl(request.creativeUrl());
        if (request.target() == null || request.target().isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "定向条件不能四维全空");
        }
    }

    private void requireHttpUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new BizException(ErrorCode.BIZ_RULE, "URL 不能为空");
        }
        String scheme;
        try {
            scheme = URI.create(url.trim()).getScheme();
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.BIZ_RULE, "URL 不合法");
        }
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new BizException(ErrorCode.BIZ_RULE, "URL 只允许 http/https");
        }
    }

    /**
     * 商家看到的广告视图：审核结果 + 投放参数（后者仅供重投表单回填，来自平台不落库）。
     *
     * <p>detailAvailable=false 表示平台列表里查不到这条广告（多为测试或历史残留的引用），
     * 此时投放参数为 null，前端必须禁用重投并说明原因，而不是笼统提示「稍后刷新」。</p>
     */
    public record MallAdView(long id, long platformAdId, String title, String status,
                             String rejectReason, LocalDateTime auditAt, LocalDateTime syncedAt,
                             boolean stale, boolean detailAvailable, String creativeType,
                             String creativeUrl, String landingUrl,
                             String billingType, BigDecimal bidPrice, BigDecimal budgetTotal,
                             BigDecimal budgetRemaining, LocalDateTime scheduleStart,
                             LocalDateTime scheduleEnd, String targetJson) {
    }
}
