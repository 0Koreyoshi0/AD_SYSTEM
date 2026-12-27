package com.adput.news.auth;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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
 * 媒体站账号绑定电商账号：绑定的结果是「这个读者账号的推荐 UID 换成电商 UID」。
 * 未绑定时用自己注册时签发的 UID 出随机广告；绑定后投放用电商 UID。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ReaderBindTest {

    private static final String STUB_UID = "U900901";

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReaderMapper readerMapper;

    /** 平台 API-01 打桩：注册/登录时签发读者自己的 UID，不依赖真实平台是否启动。 */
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
        registry.add("adput.news.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    private String registerReader(String username) throws Exception {
        String json = mockMvc.perform(post("/api/reader/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Admin@123\",\"nickname\":\"绑定测试\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    @Test
    void bind_绑定电商uid_读者uid换成电商uid且记录boundUid() throws Exception {
        String name = "bindr" + (System.nanoTime() % 1000000000L);
        try {
            String token = registerReader(name);
            Reader reader = readerMapper.selectByUsername(name);
            assertNotNull(reader, "注册后应有 reader 记录");
            assertNotNull(reader.getPlatformUid(), "注册时应签发自己的 UID");

            mockMvc.perform(post("/api/reader/bind")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"uid\":\"U100001\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));

            Reader bound = readerMapper.selectByUsername(name);
            assertEquals("U100001", bound.getBoundUid(), "绑定后应记录 boundUid");
            assertEquals("U100001", bound.getPlatformUid(), "绑定后推荐 UID 应为电商 UID");
        } finally {
            if (readerMapper.selectByUsername(name) != null) {
                readerMapper.deleteById(readerMapper.selectByUsername(name).getId());
            }
        }
    }

    @Test
    void bind_未登录_返回401() throws Exception {
        mockMvc.perform(post("/api/reader/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uid\":\"U100001\"}"))
                .andExpect(status().isUnauthorized());
    }
}
