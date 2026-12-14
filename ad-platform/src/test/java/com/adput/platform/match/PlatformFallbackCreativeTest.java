package com.adput.platform.match;

import com.adput.common.dto.AdServeItem;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第三级兜底：平台兜底创意。
 *
 * <p>默认不配置 → 不参与投放（媒体站渲染自己的占位素材），与改造前行为一致；
 * 配置了才在「可投池也空」时顶上，避免真把位子空着。</p>
 */
class PlatformFallbackCreativeTest {

    @Test
    void creative_未配置_返回空() {
        PlatformFallbackCreative creative = new PlatformFallbackCreative("", "", "");
        assertFalse(creative.enabled(), "没配置就不启用第三级兜底");
        assertTrue(creative.creative().isEmpty(), "未配置时返回空，由媒体站渲染占位素材");
    }

    @Test
    void creative_只配了图片_视为未配置() {
        PlatformFallbackCreative creative = new PlatformFallbackCreative("https://picsum.photos/seed/p/300/250",
                " ", "");
        assertTrue(creative.creative().isEmpty(), "缺落地页不算配置完整");
    }

    @Test
    void creative_已配置图片与落地页_返回一条平台创意() {
        PlatformFallbackCreative creative = new PlatformFallbackCreative("https://picsum.photos/seed/p/300/250",
                "http://127.0.0.1:8081", "广告位招租");
        Optional<AdServeItem> item = creative.creative();
        assertTrue(item.isPresent(), "配置完整时应给出平台兜底创意");
        assertEquals(0L, item.get().adId(), "平台自有素材用 adId=0，媒体站不上报曝光点击");
        assertEquals("广告位招租", item.get().title(), "标题取配置，缺省为「广告位招租」");
        assertEquals("https://picsum.photos/seed/p/300/250", item.get().imgUrl());
        assertEquals("http://127.0.0.1:8081", item.get().clickUrl());
    }
}
