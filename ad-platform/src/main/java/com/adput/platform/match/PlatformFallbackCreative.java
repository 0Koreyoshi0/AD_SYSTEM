package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 第三级兜底：平台兜底创意（需求终稿 §2 第③级）。
 *
 * <p>可投池也空时由平台自己出一张「广告位招租」素材，媒体站不必自己造占位图。
 * 默认关闭（未配置图片地址或落地页），此时返回空 → 接口回空列表，
 * 由媒体站渲染本地占位素材，跟改造前的行为一致。</p>
 */
@Component
public class PlatformFallbackCreative {

    private static final Logger log = LoggerFactory.getLogger(PlatformFallbackCreative.class);
    private static final long PLATFORM_AD_ID = 0L;

    private final String imgUrl;
    private final String clickUrl;
    private final String title;

    public PlatformFallbackCreative(
            @Value("${adput.platform.fallback-creative.img-url:}") String imgUrl,
            @Value("${adput.platform.fallback-creative.click-url:}") String clickUrl,
            @Value("${adput.platform.fallback-creative.title:}") String title) {
        this.imgUrl = imgUrl == null ? "" : imgUrl.trim();
        this.clickUrl = clickUrl == null ? "" : clickUrl.trim();
        this.title = title == null ? "" : title.trim();
    }

    /** 有配置才返回创意；adId 固定 0 表示「平台自有素材」，媒体站不上报曝光/点击。 */
    public Optional<AdServeItem> creative() {
        if (imgUrl.isEmpty() || clickUrl.isEmpty()) {
            return Optional.empty();
        }
        String name = title.isEmpty() ? "广告位招租" : title;
        log.debug("可投池为空，使用平台兜底创意：{}", name);
        return Optional.of(new AdServeItem(PLATFORM_AD_ID, name, imgUrl, clickUrl));
    }

    /** 供用例/日志判断是否启用了第三级兜底。 */
    public boolean enabled() {
        return !imgUrl.isEmpty() && !clickUrl.isEmpty();
    }
}
