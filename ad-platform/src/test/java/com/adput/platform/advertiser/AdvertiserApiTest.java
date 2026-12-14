package com.adput.platform.advertiser;

import com.adput.platform.support.AdDbTestSupport;

import com.adput.platform.ad.mapper.AdMapper;
import com.adput.platform.ad.model.Ad;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 广告主工作台 JWT 通道（v1.1 API-PA1~PA5）：范围只能是自己会员的广告。
 *
 * <p>{@code advertiser1} 属于 mall（member 2）；member 3 的广告对它必须不可见、不可改。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AdvertiserApiTest extends AdDbTestSupport {

    private static final String PASSWORD = "Admin@123";
    private static final long MY_MEMBER_ID = 2L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdMapper adMapper;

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

    private Ad newAd(String status, long memberId) {
        Ad ad = new Ad();
        ad.setMemberId(memberId);
        ad.setAdvertiserId(memberId);
        ad.setTitle("广告主测试" + System.nanoTime());
        ad.setCreativeType("IMAGE");
        ad.setCreativeUrl("https://picsum.photos/seed/adv/300/250");
        ad.setLandingUrl("http://127.0.0.1:8080/product/1");
        ad.setBillingType("CPM");
        ad.setBidPrice(new BigDecimal("6.66"));
        ad.setBudgetTotal(new BigDecimal("100.00"));
        ad.setBudgetRemaining(new BigDecimal("100.00"));
        ad.setScheduleStart(LocalDateTime.now().minusHours(1));
        ad.setScheduleEnd(LocalDateTime.now().plusDays(3));
        ad.setSlotCodes("[\"news_banner\"]");
        ad.setStatus(status);
        ad.setImpressions(0L);
        ad.setClicks(0L);
        ad.setVersion(0);
        adMapper.insert(ad);
        return ad;
    }

    @Test
    void 分页_只返回本会员的广告() throws Exception {
        Ad mine = newAd("ONLINE", MY_MEMBER_ID);
        Ad foreign = newAd("ONLINE", 3L);
        try {
            String json = mockMvc.perform(auth(get("/api/advertiser/ad/page")
                            .param("size", "100"), login("advertiser1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            String body = json;
            assertTrue(body.contains(mine.getTitle()), "应包含自己的广告");
            assertFalse(body.contains(foreign.getTitle()), "不能包含其它会员的广告");
        } finally {
            adMapper.deleteById(mine.getId());
            adMapper.deleteById(foreign.getId());
        }
    }

    @Test
    void 设置投放位_他人广告_返回40301() throws Exception {
        Ad foreign = newAd("ONLINE", 3L);
        try {
            mockMvc.perform(auth(put("/api/advertiser/ad/" + foreign.getId() + "/placement")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"slotCodes\":[\"news_banner\"]}"), login("advertiser1")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(40301));
        } finally {
            adMapper.deleteById(foreign.getId());
        }
    }

    @Test
    void 设置投放位_自己的广告_保存成功() throws Exception {
        Ad mine = newAd("ONLINE", MY_MEMBER_ID);
        try {
            mockMvc.perform(auth(put("/api/advertiser/ad/" + mine.getId() + "/placement")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"slotCodes\":[\"news_banner\"]}"), login("advertiser1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        } finally {
            adMapper.deleteById(mine.getId());
        }
    }

    @Test
    void 下线_他人广告_返回40301() throws Exception {
        Ad foreign = newAd("ONLINE", 3L);
        try {
            mockMvc.perform(auth(post("/api/advertiser/ad/offline")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"adId\":" + foreign.getId() + "}"), login("advertiser1")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(40301));
        } finally {
            adMapper.deleteById(foreign.getId());
        }
    }

    @Test
    void 统计_按站点拆分返回() throws Exception {
        String json = mockMvc.perform(auth(get("/api/advertiser/stat"), login("advertiser1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sites").isArray())
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.contains("sites"), "统计必须按站点拆分返回");
    }

    @Test
    void 重投_非REJECTED_返回40901() throws Exception {
        Ad online = newAd("ONLINE", MY_MEMBER_ID);
        try {
            String body = "{\"title\":\"改个名字\",\"creativeType\":\"IMAGE\","
                    + "\"creativeUrl\":\"https://picsum.photos/seed/adv2/300/250\","
                    + "\"landingUrl\":\"http://127.0.0.1:8080/product/2\",\"billingType\":\"CPM\","
                    + "\"bidPrice\":7.00,\"budgetTotal\":200.00,"
                    + "\"scheduleStart\":\"" + LocalDateTime.now().minusHours(1) + "\","
                    + "\"scheduleEnd\":\"" + LocalDateTime.now().plusDays(2) + "\","
                    + "\"target\":{\"categoryIds\":[],\"keywords\":[],\"regions\":[],\"hours\":[]}}";
            mockMvc.perform(auth(put("/api/advertiser/ad/" + online.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(body), login("advertiser1")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value(40901));
        } finally {
            adMapper.deleteById(online.getId());
        }
    }

    @Test
    void 广告主调admin接口_返回40301() throws Exception {
        mockMvc.perform(auth(get("/api/admin/ad/page"), login("advertiser1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }
}
