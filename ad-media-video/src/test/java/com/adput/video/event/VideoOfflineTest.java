package com.adput.video.event;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 平台不可达：视频站上报留待重试、点击照常跳转、收益 stale。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.video.platform-base-url=http://127.0.0.1:1")
class VideoOfflineTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void impression_上报失败_保留synced0() throws Exception {
        String eventId = "video-off-" + UUID.randomUUID();
        mockMvc.perform(post("/api/event/impression").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adId\":3,\"eventId\":\"" + eventId + "\",\"occurredAt\":\""
                                + LocalDateTime.now() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.synced").value(false));
        assertEquals(List.of(0), jdbc.queryForList(
                "SELECT synced FROM event_local WHERE event_id = ?", Integer.class, eventId));
    }

    @Test
    void click_平台不可达_仍302() throws Exception {
        mockMvc.perform(get("/ad/click").param("ad", "3").param("target", "http://target.example/off"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://target.example/off"));
    }

    @Test
    void revenue_平台不可达_标记stale() throws Exception {
        mockMvc.perform(get("/api/publisher/revenue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stale").value(true))
                .andExpect(jsonPath("$.data.total").value(0));
    }
}
