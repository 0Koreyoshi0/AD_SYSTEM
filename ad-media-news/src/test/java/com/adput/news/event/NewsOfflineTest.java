package com.adput.news.event;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 平台不可达：上报留待重试、点击照常跳转、收益标记 stale。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.news.platform-base-url=http://127.0.0.1:1")
class NewsOfflineTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void impression_上报失败_保留synced0待重试() throws Exception {
        String eventId = "news-off-" + UUID.randomUUID();
        mockMvc.perform(post("/api/event/impression").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":1,\"eventId\":\"" + eventId + "\",\"occurredAt\":\""
                                + LocalDateTime.now() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(true))
                .andExpect(jsonPath("$.data.synced").value(false));

        List<Integer> synced = jdbc.queryForList(
                "SELECT synced FROM event_local WHERE event_id = ?", Integer.class, eventId);
        assertEquals(List.of(0), synced, "上报失败必须保留 synced=0，等后台重试");
    }

    @Test
    void click_平台不可达_仍302跳转() throws Exception {
        mockMvc.perform(get("/ad/click").param("ad", "1").param("target", "http://target.example/offline"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://target.example/offline"));
    }

    @Test
    void revenue_平台不可达_返回缓存并标记stale() throws Exception {
        String json = mockMvc.perform(get("/api/publisher/revenue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.stale").value(true))
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.contains("\"records\":[]"), "无缓存时返回空记录，但接口不能报错");
        assertFalse(json.contains("\"stale\":false"));
    }
}
