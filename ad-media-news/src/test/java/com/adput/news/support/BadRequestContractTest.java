package com.adput.news.support;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 请求体不是合法 JSON 属于调用方问题，应返回 400 + 40001，
 * 不能落到兜底异常处理器变 500 + 50001（与平台/电商站契约保持一致）。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class BadRequestContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void impression_请求体不是合法JSON_返回400而不是500() throws Exception {
        mockMvc.perform(post("/api/event/impression")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("not-a-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }
}