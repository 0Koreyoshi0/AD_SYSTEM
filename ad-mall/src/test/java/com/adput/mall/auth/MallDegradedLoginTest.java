package com.adput.mall.auth;

import com.adput.mall.support.MallDbTestSupport;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台不可达时的降级：登录仍成功，uid=null，degraded=true（Review Focus #2 的近端兜底）。
 * 这里把平台地址指向一个必然拒绝连接的端口。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.mall.platform-base-url=http://127.0.0.1:1")
class MallDegradedLoginTest extends MallDbTestSupport {

    private static final String DEMO_HASH = "$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConsumerMapper consumerMapper;

    @Test
    void consumerLogin_平台不可达_降级登录成功() throws Exception {
        String username = "degraded" + (System.currentTimeMillis() % 1000000);
        Consumer consumer = new Consumer();
        consumer.setUsername(username);
        consumer.setPasswordHash(DEMO_HASH);
        consumer.setNickname("降级用户");
        consumer.setStatus(1);
        consumerMapper.insert(consumer);

        String body = "{\"username\":\"" + username + "\",\"password\":\"Admin@123\",\"userType\":\"CONSUMER\"}";
        long start = System.currentTimeMillis();
        String json = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andReturn().getResponse().getContentAsString();
        long elapsed = System.currentTimeMillis() - start;

        assertNull(JsonPath.read(json, "$.data.uid"));
        assertTrue(elapsed < 3000, "降级必须在 3 秒内返回，实际 " + elapsed + "ms");
    }
}
