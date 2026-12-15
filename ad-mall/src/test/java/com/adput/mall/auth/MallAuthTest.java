package com.adput.mall.auth;

import com.adput.mall.support.MallDbTestSupport;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 电商站登录 + 全局 UID 绑定。平台 API-01 用 JDK 内置 HttpServer 打桩，
 * 因此这里测的是真实的 MallIdentityClient（含签名生成与 JSON 解析）。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class MallAuthTest extends MallDbTestSupport {

    private static final String DEMO_HASH = "$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG";
    private static final String STUB_UID = "U900001";

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConsumerMapper consumerMapper;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/identity/issue", exchange -> {
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"uid\":\"" + STUB_UID
                        + "\",\"ticket\":\"stub-ticket\",\"expireAt\":4102444800000}}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            stub.start();
        }
        registry.add("adput.mall.platform-base-url", () -> "http://127.0.0.1:" + stubPort);
    }

    @AfterAll
    static void stopStub() {
        if (stub != null) {
            stub.stop(0);
        }
    }

    private String loginJson(String username, String password, String userType) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"userType\":\"" + userType + "\"}";
        return mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void merchantLogin_正确口令_返回token与MERCHANT() throws Exception {
        String json = loginJson("malladmin", "Admin@123", "MERCHANT");
        String token = JsonPath.read(json, "$.data.token");
        assertFalse(token.isBlank(), "token 不应为空");
        assertEquals("MERCHANT", JsonPath.read(json, "$.data.userType"));
    }

    @Test
    void login_省略userType_按账号自动识别身份() throws Exception {
        String merchantJson = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"malladmin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertEquals("MERCHANT", JsonPath.read(merchantJson, "$.data.userType"));

        String username = "auto" + (System.currentTimeMillis() % 1000000);
        Consumer consumer = new Consumer();
        consumer.setUsername(username);
        consumer.setPasswordHash(DEMO_HASH);
        consumer.setNickname("自动识别");
        consumer.setStatus(1);
        consumerMapper.insert(consumer);

        String consumerJson = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertEquals("CONSUMER", JsonPath.read(consumerJson, "$.data.userType"));
    }

    @Test
    void login_错误口令_返回40101() throws Exception {
        String body = "{\"username\":\"malladmin\",\"password\":\"wrong\",\"userType\":\"MERCHANT\"}";
        mockMvc.perform(post("/api/mall/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void consumerLogin_首次登录_绑定平台uid() throws Exception {
        String username = "newbie" + (System.currentTimeMillis() % 1000000);
        Consumer consumer = new Consumer();
        consumer.setUsername(username);
        consumer.setPasswordHash(DEMO_HASH);
        consumer.setNickname("新用户");
        consumer.setStatus(1);
        consumerMapper.insert(consumer);

        String json = loginJson(username, "Admin@123", "CONSUMER");
        assertEquals(STUB_UID, JsonPath.read(json, "$.data.uid"));

        Consumer reloaded = consumerMapper.selectById(consumer.getId());
        assertEquals(STUB_UID, reloaded.getPlatformUid(), "首次登录应把平台 UID 回写到本地库");
    }

    @Test
    void consumerLogin_二次登录_uid不变() throws Exception {
        String username = "repeat" + (System.currentTimeMillis() % 1000000);
        Consumer consumer = new Consumer();
        consumer.setUsername(username);
        consumer.setPasswordHash(DEMO_HASH);
        consumer.setNickname("复访用户");
        consumer.setStatus(1);
        consumerMapper.insert(consumer);

        String first = JsonPath.read(loginJson(username, "Admin@123", "CONSUMER"), "$.data.uid");
        String second = JsonPath.read(loginJson(username, "Admin@123", "CONSUMER"), "$.data.uid");
        assertEquals(first, second, "二次登录必须拿到同一个 UID");
    }

    @Test
    void me_无token_返回40101() throws Exception {
        mockMvc.perform(get("/api/mall/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }
}
