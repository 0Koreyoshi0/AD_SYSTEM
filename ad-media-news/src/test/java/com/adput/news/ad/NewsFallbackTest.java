package com.adput.news.ad;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 平台不可达时，广告位返回本地占位素材且仍是 code=0（Review Focus #2）。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.news.platform-base-url=http://127.0.0.1:1")
class NewsFallbackTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void slotAds_平台不可达_返回兜底且200() throws Exception {
        String json = mockMvc.perform(get("/api/slot/news_banner/ads").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.fallback").value(true))
                .andReturn().getResponse().getContentAsString();

        List<Integer> ids = JsonPath.read(json, "$.data.ads[*].adId");
        assertFalse(ids.isEmpty(), "降级也要给占位广告，页面不能白壳子");
        assertTrue(ids.contains(0), "占位广告 adId 固定为 0");
    }
}
