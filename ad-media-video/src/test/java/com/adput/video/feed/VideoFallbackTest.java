package com.adput.video.feed;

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

/** 平台不可达：贴片返回空广告，视频流照常。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.video.platform-base-url=http://127.0.0.1:1")
class VideoFallbackTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void slot_平台不可达_返回空广告且feed正常() throws Exception {
        mockMvc.perform(get("/api/slot/video_preroll/ads").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.fallback").value(true))
                .andExpect(jsonPath("$.data.ads").isEmpty());

        String feed = mockMvc.perform(get("/api/video/feed").param("size", "3").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(feed, "$.data.records[*].id");
        assertFalse(ids.isEmpty(), "广告不可用不能影响视频流");
        assertTrue(feed.contains("\"preroll\":null"), "降级时贴片为 null");
    }
}
