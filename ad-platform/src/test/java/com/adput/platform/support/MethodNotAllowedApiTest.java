package com.adput.platform.support;

import com.adput.platform.support.AdDbTestSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 请求方法用错不该被当成「系统内部错误」。
 *
 * <p>回归点：POST 一个只注册了 GET 的接口时，框架抛
 * {@code HttpRequestMethodNotSupportedException}，落到兜底的 Exception 处理器，
 * 返回 500 + 50001「系统内部错误」，看起来像后端崩了。</p>
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class MethodNotAllowedApiTest extends AdDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void post_只支持GET的接口_返回405且非系统错误() throws Exception {
        String json = mockMvc.perform(post("/openapi/ad/serve")
                        .param("slotCode", "news_banner").param("uid", "U100001"))
                .andExpect(status().isMethodNotAllowed())
                .andReturn().getResponse().getContentAsString();
        assertFalse(json.contains("50001"), "方法用错不应报系统内部错误：" + json);
        assertTrue(json.contains("40001") || json.contains("40501"), "应给参数/方法类错误码：" + json);
    }
}
