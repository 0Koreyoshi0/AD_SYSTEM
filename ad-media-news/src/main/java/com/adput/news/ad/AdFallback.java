package com.adput.news.ad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 本地兜底素材：平台不可达且无缓存时，页面照常渲染一条「自家推广位」，不开天窗。
 */
@Component
public class AdFallback {

    private final String siteHome;

    public AdFallback(@Value("${adput.news.site-home:http://127.0.0.1:8082}") String siteHome) {
        this.siteHome = siteHome;
    }

    public List<AdServeItemView> items(String slotCode) {
        return List.of(new AdServeItemView(0L, "今日快讯 · 广告位招租",
                "https://picsum.photos/seed/fallback-" + slotCode + "/300/250", siteHome));
    }
}
