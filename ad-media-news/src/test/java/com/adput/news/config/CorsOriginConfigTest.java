package com.adput.news.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 白名单可配置：部署站点放行，未配置来源仍拒绝。 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.cors.allowed-origin-patterns=http://43.142.11.3:8003")
class CorsOriginConfigTest {

    private static final String DEPLOYED_ORIGIN = "http://43.142.11.3:8003";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void get文章列表_Origin在配置白名单内_放行并回显跨域头() throws Exception {
        mockMvc.perform(get("/api/news/list").header(HttpHeaders.ORIGIN, DEPLOYED_ORIGIN))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, DEPLOYED_ORIGIN));
    }

    @Test
    void get_Origin不在配置白名单内_仍被拒绝() throws Exception {
        mockMvc.perform(get("/api/news/list")
                        .header(HttpHeaders.ORIGIN, "http://evil.example.com"))
                .andExpect(status().isForbidden());
    }
}
