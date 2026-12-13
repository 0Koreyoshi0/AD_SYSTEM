package com.adput.mall.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 部署到公网后，浏览器同源 POST 也会带 Origin 头；
 * 白名单必须可配置，否则站点自己的登录请求会被 CORS 处理器拦成 403。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.cors.allowed-origin-patterns=http://43.142.11.3:8001")
class CorsOriginConfigTest {

    private static final String DEPLOYED_ORIGIN = "http://43.142.11.3:8001";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void post登录_Origin在配置白名单内_放行并回显跨域头() throws Exception {
        String body = "{\"username\":\"malladmin\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}";
        mockMvc.perform(post("/api/mall/login")
                        .header(HttpHeaders.ORIGIN, DEPLOYED_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, DEPLOYED_ORIGIN));
    }

    @Test
    void get_Origin不在配置白名单内_仍被拒绝() throws Exception {
        mockMvc.perform(get("/api/public/category")
                        .header(HttpHeaders.ORIGIN, "http://evil.example.com"))
                .andExpect(status().isForbidden());
    }
}
