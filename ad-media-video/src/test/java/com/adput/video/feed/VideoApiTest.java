package com.adput.video.feed;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 短视频站：视频流 + 贴片广告。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class VideoApiTest {

    private static HttpServer stub;
    private static int stubPort;

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/ad/serve", exchange -> {
                String body = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"requestId\":\"req-v\",\"fallback\":false,"
                        + "\"ads\":[{\"adId\":3,\"title\":\"闪影会员季卡\","
                        + "\"imgUrl\":\"https://picsum.photos/seed/v/640/360\","
                        + "\"clickUrl\":\"http://127.0.0.1:8083/v/9\"}]}}";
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
    void feed_返回10条视频() throws Exception {
        String json = mockMvc.perform(get("/api/video/feed").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.records[*].id");
        assertEquals(10, ids.size(), "种子共 10 条视频，一页取完");
    }

    @Test
    void feed_每条带preroll字段且可为空() throws Exception {
        String anonymous = mockMvc.perform(get("/api/video/feed").param("size", "3"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(anonymous.contains("\"preroll\":null"), "未登录时 preroll 为 null 但字段存在");

        String logged = mockMvc.perform(get("/api/video/feed").param("size", "3").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number prerollAdId = JsonPath.read(logged, "$.data.records[0].preroll.adId");
        assertEquals(3, prerollAdId.intValue(), "登录后应带上贴片广告");
    }

    @Test
    void slot_preroll_返回广告时带skipAfter5() throws Exception {
        mockMvc.perform(get("/api/slot/video_preroll/ads").param("uid", "U100001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.ads[0].skipAfter").value(5));
    }

    @Test
    void viewerLogin_错误口令_返回40101() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/viewer/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"viewer1\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void feed_未登录_不请求平台也能出流() throws Exception {
        String json = mockMvc.perform(get("/api/video/feed").param("size", "2"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.records[*].id");
        assertFalse(ids.isEmpty(), "视频流不能因为广告缺席而变空");
    }
}
