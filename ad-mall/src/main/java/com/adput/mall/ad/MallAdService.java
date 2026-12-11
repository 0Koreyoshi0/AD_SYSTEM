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

/**
 * 电商站的投放入口：表单 → 平台 API（站点不存广告数据，只存引用）。
 *
 * <p>前端校验镜像平台规则，避免用户填完一半才被平台拒绝；但最终裁决仍在平台。</p>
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

    public MallAdView create(MallLoginUser loginUser, AdSubmitRequest request) {
        validate(request);
        AdSubmitResult result = platformAdClient.submit(request);
        AdRef ref = new AdRef();
        ref.setMerchantId(loginUser.userId());
        ref.setPlatformAdId(result.adId());
        ref.setTitle(request.title().trim());
        ref.setStatus(result.status());
        ref.setSyncedAt(LocalDateTime.now());
        adRefMapper.insert(ref);
        return new MallAdView(ref.getId(), ref.getPlatformAdId(), ref.getTitle(), ref.getStatus(),
                ref.getSyncedAt(), false);
    }

    /** 列表：平台可达则同步一次状态，不可达就用本地缓存并标记 stale。 */
    public List<MallAdView> list(MallLoginUser loginUser) {
        List<AdRef> refs = adRefMapper.selectList(
                new QueryWrapper<AdRef>().eq("merchant_id", loginUser.userId()).orderByDesc("id"));
        boolean stale = false;
        Map<Long, String> remoteStatus = new HashMap<>();
        try {
            platformAdClient.pageByMember(loginUser.userId())
                    .forEach(item -> remoteStatus.put(item.id(), item.status()));
        } catch (RuntimeException e) {
            stale = true;
            log.warn("平台广告状态同步失败，返回缓存：{}", e.toString());
        }

        List<MallAdView> views = new ArrayList<>();
        for (AdRef ref : refs) {
            String fresh = remoteStatus.get(ref.getPlatformAdId());
            if (fresh != null && !fresh.equals(ref.getStatus())) {
                ref.setStatus(fresh);
                ref.setSyncedAt(LocalDateTime.now());
                adRefMapper.updateById(ref);
            }
            views.add(new MallAdView(ref.getId(), ref.getPlatformAdId(), ref.getTitle(), ref.getStatus(),
                    ref.getSyncedAt(), stale));
        }
        return views;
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

    /** 商家看到的广告视图。 */
    public record MallAdView(long id, long platformAdId, String title, String status,
                             LocalDateTime syncedAt, boolean stale) {
    }
}
