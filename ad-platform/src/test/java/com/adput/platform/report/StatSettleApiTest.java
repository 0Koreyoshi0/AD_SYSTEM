package com.adput.platform.report;

import com.adput.platform.support.AdDbTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 手动日结接口：媒体收益读 settlement_daily，定时任务只在 00:05 结算「昨天」，
 * 测试与演示当天看不到收益，故提供幂等的手动入口。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class StatSettleApiTest extends AdDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    private String token(String username) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"Admin@123\"}";
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    @Test
    void settle_管理员指定日期_返回当天结算结果() throws Exception {
        String json = mockMvc.perform(post("/api/admin/stat/settle").param("date", "2026-01-01")
                        .header("Authorization", "Bearer " + token("admin")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(0, (int) JsonPath.read(json, "$.code"), "手动日结应成功：" + json);
        assertEquals("2026-01-01", JsonPath.read(json, "$.data.statDate"));
        assertNotNull(JsonPath.read(json, "$.data.ads"), "应返回处理的广告条数：" + json);
    }

    @Test
    void settle_不传日期_默认结算昨天() throws Exception {
        String json = mockMvc.perform(post("/api/admin/stat/settle")
                        .header("Authorization", "Bearer " + token("admin")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String statDate = JsonPath.read(json, "$.data.statDate");
        assertTrue(statDate.matches("\\d{4}-\\d{2}-\\d{2}"), "缺省应结算昨天，实际 " + statDate);
    }

    @Test
    void settle_非管理员_被拒绝() throws Exception {
        String json = mockMvc.perform(post("/api/admin/stat/settle")
                        .header("Authorization", "Bearer " + token("advertiser1")))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertTrue(json.contains("40301"), "非管理员不得触发日结：" + json);
    }
}
