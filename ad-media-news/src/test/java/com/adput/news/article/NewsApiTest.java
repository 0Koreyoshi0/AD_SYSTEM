package com.adput.news.article;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 新闻站基础接口：列表、详情、读者登录。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class NewsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void articleList_返回种子12篇中的第一页() throws Exception {
        String json = mockMvc.perform(get("/api/news/list").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(json, "$.data.records[*].id");
        assertEquals(10, ids.size(), "第一页应为 10 条");
        assertTrue(((Number) JsonPath.read(json, "$.data.total")).intValue() >= 12, "种子共 12 篇文章");
    }

    @Test
    void articleDetail_存在_返回正文() throws Exception {
        mockMvc.perform(get("/api/news/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.title").isNotEmpty());
    }

    @Test
    void articleDetail_不存在_返回40401() throws Exception {
        mockMvc.perform(get("/api/news/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void readerLogin_错误口令_返回40101() throws Exception {
        mockMvc.perform(post("/api/reader/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"reader1\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }
}
