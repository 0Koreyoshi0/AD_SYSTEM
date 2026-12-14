package com.adput.platform.support;

import com.adput.platform.support.AdDbTestSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 未知路径应返回 404 + 40401，不能把"URL 写错"伪装成服务故障。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class UnknownPathTest extends AdDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    /**
     * 用非拦截前缀验证：{@code /api/**} 会先被 JWT 拦截器挡成 401（鉴权在路由之前），
     * 那是另一回事；这里要确认的是"没匹配到任何 handler"时的状态码映射。
     */
    @Test
    void unknownPath_返回404而不是500() throws Exception {
        mockMvc.perform(get("/definitely-not-here"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }
}
