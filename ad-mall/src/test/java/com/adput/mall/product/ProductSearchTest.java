package com.adput.mall.product;

import com.adput.mall.support.MallDbTestSupport;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 公开商品目录的关键字搜索：按商品名与关键词模糊匹配。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchTest extends MallDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 搜索关键字_命中商品名() throws Exception {
        String json = mockMvc.perform(get("/api/public/product").param("q", "手机"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> names = JsonPath.read(json, "$.data.records[*].name");
        assertTrue(names.stream().anyMatch(n -> n.contains("手机")), "应命中名称含「手机」的商品：" + names);
    }

    @Test
    void 搜索关键字_命中关键词字段() throws Exception {
        // 关键词字段含「旗舰机」，商品名里没有这三个字
        String json = mockMvc.perform(get("/api/public/product").param("q", "旗舰机"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> names = JsonPath.read(json, "$.data.records[*].name");
        assertTrue(names.stream().anyMatch(n -> n.contains("旗舰手机")), "应命中关键词含「旗舰机」的商品：" + names);
    }

    @Test
    void 搜索_不匹配任何商品_返回空列表() throws Exception {
        String json = mockMvc.perform(get("/api/public/product").param("q", "绝对不会存在的商品xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<?> records = JsonPath.read(json, "$.data.records");
        assertEquals(0, records.size());
        Number total = JsonPath.read(json, "$.data.total");
        assertEquals(0, total.intValue());
    }

    @Test
    void 搜索_空关键字_等同不过滤() throws Exception {
        String all = mockMvc.perform(get("/api/public/product").param("size", "50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String blank = mockMvc.perform(get("/api/public/product").param("size", "50").param("q", "   "))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> allIds = JsonPath.read(all, "$.data.records[*].id");
        List<Integer> blankIds = JsonPath.read(blank, "$.data.records[*].id");
        assertEquals(allIds, blankIds, "空白关键字不应过滤掉商品");
    }

    @Test
    void 搜索_下架商品不出现() throws Exception {
        // 用商家登录建一个下架商品，再搜它
        String username = "searcher" + (System.currentTimeMillis() % 1000000);
        String login = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"malladmin\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = JsonPath.read(login, "$.data.token");

        String name = "独特下架测试商品" + username;
        String created = mockMvc.perform(post("/api/mall/product")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"price\":10,\"categoryId\":4,\"status\":0,\"keywords\":\"测试\",\"coverUrl\":\"x\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = ((Number) JsonPath.read(created, "$.data.id")).longValue();

        String search = mockMvc.perform(get("/api/public/product").param("q", name))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> ids = JsonPath.read(search, "$.data.records[*].id");
        assertTrue(!ids.contains((int) id), "下架商品不应被公开搜索命中");
    }
}
