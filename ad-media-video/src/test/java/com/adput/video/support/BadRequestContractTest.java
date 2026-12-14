package com.adput.video.support;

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

/** 同图文站：畸形 JSON 应 400 + 40001，而不是 500 + 50001。 */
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