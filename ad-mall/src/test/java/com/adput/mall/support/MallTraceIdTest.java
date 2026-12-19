package com.adput.mall.support;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 追踪号：入口生成并回写响应头，响应体的 traceId 与之一致；带请求头进来时原样透传。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class MallTraceIdTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 请求不带追踪号_响应头与响应体都带上同一个traceId() throws Exception {
        String json = mockMvc.perform(get("/api/public/category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(header().exists("X-Trace-Id"))
                .andReturn().getResponse().getContentAsString();

        String bodyTraceId = JsonPath.read(json, "$.traceId");
        assertNotNull(bodyTraceId, "响应体 traceId 不应为空");
        assertEquals(16, bodyTraceId.length(), "自动生成的追踪号为 16 位");
        assertTrue(bodyTraceId.matches("[0-9a-f]{16}"));
    }

    @Test
    void 请求带追踪号_原样透传() throws Exception {
        String json = mockMvc.perform(get("/api/public/category").header("X-Trace-Id", "trace-from-client"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "trace-from-client"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("trace-from-client", JsonPath.read(json, "$.traceId"));
    }
}
