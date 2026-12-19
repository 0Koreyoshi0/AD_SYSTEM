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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 电商站注册：商家 / 消费者各一张表，账号全局唯一（两张表都不能撞名）。
 * 平台 API-01 用 JDK 内置 HttpServer 打桩，注册成功后可直接用同一账号登录。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class MallRegisterTest extends MallDbTestSupport {

    private static final String STUB_UID = "U900002";

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MerchantMapper merchantMapper;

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

    private String registerJson(String body) throws Exception {
        return mockMvc.perform(post("/api/mall/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void register_消费者_写入consumer表并可登录() throws Exception {
        String username = "regc" + (System.currentTimeMillis() % 1000000);
        String json = registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\","
                + "\"userType\":\"CONSUMER\",\"nickname\":\"新买家\"}");
        assertEquals("CONSUMER", JsonPath.read(json, "$.data.userType"));
        assertNotNull(consumerMapper.selectByUsername(username), "应写入 consumer 表");

        mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"CONSUMER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void register_商家_写入merchant表并可登录() throws Exception {
        String username = "regm" + (System.currentTimeMillis() % 1000000);
        String json = registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\","
                + "\"userType\":\"MERCHANT\",\"shopName\":\"测试店铺\"}");
        assertEquals("MERCHANT", JsonPath.read(json, "$.data.userType"));
        Merchant merchant = merchantMapper.selectByUsername(username);
        assertNotNull(merchant, "应写入 merchant 表");
        assertEquals("测试店铺", merchant.getMerchantName());

        mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"MERCHANT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void register_重复账号_返回40901() throws Exception {
        String username = "regd" + (System.currentTimeMillis() % 1000000);
        registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"CONSUMER\"}");
        mockMvc.perform(post("/api/mall/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"CONSUMER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void register_跨表重名_也返回40901() throws Exception {
        String username = "regx" + (System.currentTimeMillis() % 1000000);
        Consumer consumer = new Consumer();
        consumer.setUsername(username);
        consumer.setPasswordHash("$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG");
        consumer.setNickname("占位");
        consumer.setStatus(1);
        consumerMapper.insert(consumer);

        mockMvc.perform(post("/api/mall/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"MERCHANT\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void register_口令太短_返回40001() throws Exception {
        String username = "regs" + (System.currentTimeMillis() % 1000000);
        mockMvc.perform(post("/api/mall/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123\",\"userType\":\"CONSUMER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        assertEquals(null, consumerMapper.selectByUsername(username), "校验失败不应写入");
    }

    @Test
    void register_缺少身份_自动按账号判断消费者() throws Exception {
        String username = "rega" + (System.currentTimeMillis() % 1000000);
        String json = registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\"}");
        assertEquals("CONSUMER", JsonPath.read(json, "$.data.userType"));
    }

    @Test
    void register_成功返回token_可直接进入登录态() throws Exception {
        String username = "regt" + (System.currentTimeMillis() % 1000000);
        String json = registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"userType\":\"CONSUMER\"}");
        String token = JsonPath.read(json, "$.data.token");
        assertTrue(token != null && !token.isBlank(), "注册后应返回可用 token");
    }
}
