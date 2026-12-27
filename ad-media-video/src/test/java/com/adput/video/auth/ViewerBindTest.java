package com.adput.video.auth;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 视频站观众账号：注册时签发自己的 UID；绑定电商账号后换用电商 UID。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ViewerBindTest {

    private static final String STUB_UID = "U900902";

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 平台 API-01 打桩：注册观众时签发观众自己的 UID，不依赖 8081 真实平台。 */
    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/identity/issue", exchange -> {
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"uid\":\"" + STUB_UID
                        + "\",\"ticket\":\"stub-ticket\",\"expireAt\":4102416000000}}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            stub.createContext("/openapi/identity/merge", exchange -> {
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":null}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            stub.start();
        }
        registry.add("adput.video.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    @Test
    void register_签发自己的uid_与登录返回一致() throws Exception {
        String name = "vbnd" + (System.nanoTime() % 1000000000L);
        try {
            String json = mockMvc.perform(post("/api/viewer/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + name + "\",\"password\":\"Admin@123\",\"nickname\":\"绑定测试\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andReturn().getResponse().getContentAsString();
            String token = JsonPath.read(json, "$.data.token");
            String uid = JsonPath.read(json, "$.data.uid");
            assertNotNull(uid, "注册后应签发自己的 UID");
            assertNotNull(token);

            mockMvc.perform(post("/api/viewer/bind")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"uid\":\"U100001\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));

            String login = mockMvc.perform(post("/api/viewer/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + name + "\",\"password\":\"Admin@123\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertEquals("U100001", JsonPath.read(login, "$.data.uid"), "绑定后登录返回的 uid 应为电商 UID");
            assertEquals("U100001", JsonPath.read(login, "$.data.boundUid"), "绑定后应返回 boundUid");
        } finally {
            // 清理测试观众
            jdbcTemplate.update("DELETE FROM reader WHERE username = ?", name);
        }
    }

    @Test
    void bind_未登录_返回401() throws Exception {
        mockMvc.perform(post("/api/viewer/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uid\":\"U100001\"}"))
                .andExpect(status().isUnauthorized());
    }

}
