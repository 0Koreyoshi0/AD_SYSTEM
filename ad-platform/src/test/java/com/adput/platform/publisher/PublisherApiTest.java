package com.adput.platform.publisher;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.platform.ad.mapper.AdSlotMapper;
import com.adput.platform.ad.model.AdSlot;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 媒体工作台 JWT 通道（v1.1 API-PB1~PB4）：只能看/启停自己站点的广告位。
 *
 * <p>{@code publisher1} 是今日快讯主编（member 3 → news），
 * 视频站（video_preroll / video_feed）的点位对它必须不可见、不可改。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class PublisherApiTest extends AdDbTestSupport {

    private static final String PASSWORD = "Admin@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdSlotMapper adSlotMapper;

    private String login(String username) throws Exception {
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    @Test
    void 广告位列表_只返回本站点位() throws Exception {
        String json = mockMvc.perform(auth(get("/api/publisher/slots"), login("publisher1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.contains("news_banner"), "应包含本站的广告位");
        assertFalse(json.contains("video_preroll"), "不能包含其它站点的广告位");
        assertTrue(json.contains("capacity"), "v1.1：列表要带容量");
    }

    @Test
    void 启停_跨站点位_返回40301() throws Exception {
        mockMvc.perform(auth(put("/api/publisher/slots/video_preroll/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"), login("publisher1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void 启停_自己点位_状态落库() throws Exception {
        AdSlot slot = adSlotMapper.selectBySlotCode("news_sidebar");
        int original = slot.getStatus() == null ? 1 : slot.getStatus();
        try {
            mockMvc.perform(auth(put("/api/publisher/slots/news_sidebar/status")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"),
                    login("publisher1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
            assertTrue(adSlotMapper.selectBySlotCode("news_sidebar").getStatus() == 0,
                    "关闭后 ad_slot.status 应为 0");
        } finally {
            AdSlot restore = new AdSlot();
            restore.setId(slot.getId());
            restore.setStatus(original);
            adSlotMapper.updateById(restore);
        }
    }

    @Test
    void 分位数据_含未填充率() throws Exception {
        String json = mockMvc.perform(auth(get("/api/publisher/stat"), login("publisher1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.unfilledRate").exists())
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.contains("unfilled"), "v1.1：媒体要能看到未填充情况，实际 " + json);
    }

    @Test
    void 结算单_只本站() throws Exception {
        mockMvc.perform(auth(get("/api/publisher/settlement"), login("publisher1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.records").isArray());
    }

    @Test
    void 媒体调advertiser接口_返回40301() throws Exception {
        mockMvc.perform(auth(get("/api/advertiser/ad/page"), login("publisher1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }
}
