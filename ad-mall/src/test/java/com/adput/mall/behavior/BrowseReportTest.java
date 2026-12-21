package com.adput.mall.behavior;

import com.adput.mall.support.MallDbTestSupport;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 埋点采集与异步上报。平台 API-03 用 JDK HttpServer 打桩，可切换成功/失败。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class BrowseReportTest extends MallDbTestSupport {

    private static final AtomicInteger PLATFORM_STATUS = new AtomicInteger(200);
    private static HttpServer stub;
    private static int stubPort;

    /** 用例专用消费者账号（跑完删掉，别把开发库堆满测试账号）。 */
    private static final String CONSUMER = "browse_probe_user";

    /** 桩平台给新账号签发的全局 UID。 */
    private static final String STUB_UID = "U900900";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private javax.sql.DataSource dataSource;

    @org.junit.jupiter.api.AfterEach
    void dropConsumer() {
        try (java.sql.Connection c = dataSource.getConnection();
             java.sql.Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM consumer WHERE username = '" + CONSUMER + "'");
        } catch (Exception ignored) {
            // 清理失败不影响用例结论
        }
    }

    @Autowired
    private BrowseLogMapper browseLogMapper;

    @Autowired
    private RetryJob retryJob;

    @DynamicPropertySource
    static void platformBaseUrl(DynamicPropertyRegistry registry) throws IOException {
        if (stub == null) {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stubPort = stub.getAddress().getPort();
            stub.createContext("/openapi/behavior/browse", exchange -> {
                byte[] bytes = "{\"code\":0,\"msg\":\"ok\",\"data\":{\"profileUpdated\":true}}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
                exchange.sendResponseHeaders(PLATFORM_STATUS.get(), bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            // 注册消费者会先换全局 UID；桩也要应答身份签发，否则新账号 uid 为空、埋点被跳过
            stub.createContext("/openapi/identity/issue", exchange -> {
                byte[] bytes = ("{\"code\":0,\"msg\":\"ok\",\"data\":{\"uid\":\"" + STUB_UID
                        + "\",\"ticket\":\"stub-ticket\",\"expireAt\":4102416000000}}")
                        .getBytes(StandardCharsets.UTF_8);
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

    @BeforeEach
    void resetStatus() {
        PLATFORM_STATUS.set(200);
    }

    private String consumerToken() throws Exception {
        // 基线库不再预置 consumer1（演示时由人自己注册），用例自己准备一个专用消费者账号
        String register = "{\"username\":\"" + CONSUMER + "\",\"password\":\"Admin@123\","
                + "\"userType\":\"CONSUMER\",\"nickname\":\"埋点测试\"}";
        mockMvc.perform(post("/api/mall/register").contentType(MediaType.APPLICATION_JSON).content(register));
        String body = "{\"username\":\"" + CONSUMER + "\",\"password\":\"Admin@123\",\"userType\":\"CONSUMER\"}";
        String json = mockMvc.perform(post("/api/mall/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    private long browse(String token, long productId) throws Exception {
        String json = mockMvc.perform(post("/api/mall/browse")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"staySeconds\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.data")).longValue();
    }

    /** 异步线程写完库需要一点时间，最多等 3 秒。 */
    private BrowseLog awaitLog(Long id, java.util.function.Predicate<BrowseLog> predicate) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 3000;
        BrowseLog log = browseLogMapper.selectById(id);
        while (System.currentTimeMillis() < deadline) {
            if (log != null && predicate.test(log)) {
                return log;
            }
            Thread.sleep(50);
            log = browseLogMapper.selectById(id);
        }
        return log;
    }

    @Test
    void 详情页_登录后浏览_写一条browseLog() throws Exception {
        String token = consumerToken();
        long consumerId = consumerId();
        mockMvc.perform(get("/api/public/product/2").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        long deadline = System.currentTimeMillis() + 3000;
        boolean found = false;
        while (System.currentTimeMillis() < deadline && !found) {
            found = browseLogMapper.selectCount(
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<BrowseLog>()
                            .eq("product_id", 2).eq("consumer_id", consumerId)) > 0;
            if (!found) {
                Thread.sleep(50);
            }
        }
        assertTrue(found, "详情页应写入一条 browse_log");
    }

    /** 用例账号的真实自增 id（基线库不再有 id=1 的种子消费者）。 */
    private long consumerId() throws Exception {
        try (java.sql.Connection c = dataSource.getConnection();
             java.sql.Statement s = c.createStatement();
             java.sql.ResultSet rs = s.executeQuery(
                     "SELECT id FROM consumer WHERE username = '" + CONSUMER + "'")) {
            return rs.next() ? rs.getLong(1) : -1L;
        }
    }

    @Test
    void 上报成功_reported置1() throws Exception {
        String token = consumerToken();
        long id = browse(token, 1);
        BrowseLog log = awaitLog(id, l -> l.getReported() != null && l.getReported() == 1);
        assertNotNull(log);
        assertEquals(1, log.getReported(), "上报成功后 reported 应为 1");
    }

    @Test
    void 上报失败_retryCount递增且仍reported0() throws Exception {
        PLATFORM_STATUS.set(500);
        String token = consumerToken();
        long id = browse(token, 1);
        BrowseLog log = awaitLog(id, l -> l.getRetryCount() != null && l.getRetryCount() >= 1);
        assertNotNull(log);
        assertEquals(0, log.getReported(), "上报失败 reported 仍为 0");
        assertTrue(log.getRetryCount() >= 1, "retry_count 应递增");
    }

    @Test
    void 埋点_平台不可达_详情页仍200且under300ms() throws Exception {
        PLATFORM_STATUS.set(500);
        String token = consumerToken();
        long start = System.currentTimeMillis();
        mockMvc.perform(post("/api/mall/browse")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"staySeconds\":3}"))
                .andExpect(status().isOk());
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(elapsed < 300, "采集接口不应等待平台，实际 " + elapsed + "ms");
    }

    @Test
    void retryJob_到期记录_重试一次() throws Exception {
        PLATFORM_STATUS.set(500);
        BrowseLog stale = new BrowseLog();
        stale.setConsumerId(1L);
        stale.setPlatformUid("U100001");
        stale.setProductId(1L);
        stale.setCategoryId(6L);
        stale.setKeywords("手机");
        stale.setStaySeconds(9);
        stale.setReported(0);
        stale.setRetryCount(0);
        stale.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        browseLogMapper.insert(stale);

        int retried = retryJob.runOnce();
        assertTrue(retried >= 1, "至少重试一条");
        BrowseLog reloaded = browseLogMapper.selectById(stale.getId());
        assertEquals(1, reloaded.getRetryCount(), "重试一次后 retry_count=1");
        assertEquals(0, reloaded.getReported(), "仍为未上报");
    }
}
