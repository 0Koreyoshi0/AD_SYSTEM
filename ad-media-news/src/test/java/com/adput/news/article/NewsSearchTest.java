package com.adput.news.article;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 新闻列表关键字搜索：按标题与摘要模糊匹配，分页与 total 同条件。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class NewsSearchTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 搜索关键字_命中标题() throws Exception {
        // 标题里出现的关键字（「科技」只在 category 字段，不参与搜索）
        String json = mockMvc.perform(get("/api/news/list").param("q", "手机"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> titles = JsonPath.read(json, "$.data.records[*].title");
        assertTrue(titles.stream().anyMatch(t -> t.contains("手机")), "应命中标题含「手机」的文章：" + titles);
    }

    @Test
    void 搜索关键字_命中摘要() throws Exception {
        // 取一篇种子文章摘要里独有的片段（摘要命中而标题不含）
        String json = mockMvc.perform(get("/api/news/list").param("size", "50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> summaries = JsonPath.read(json, "$.data.records[*].summary");
        String snippet = summaries.stream().filter(s -> s != null && s.length() >= 4)
                .map(s -> s.substring(0, 4)).findFirst().orElse(null);
        assertTrue(snippet != null && !snippet.isBlank(), "种子文章摘要不应为空");

        String hit = mockMvc.perform(get("/api/news/list").param("q", snippet))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> hitTitles = JsonPath.read(hit, "$.data.records[*].title");
        List<String> hitSummaries = JsonPath.read(hit, "$.data.records[*].summary");
        boolean matched = hitTitles.stream().anyMatch(t -> t != null && t.contains(snippet))
                || hitSummaries.stream().anyMatch(s -> s != null && s.contains(snippet));
        assertTrue(matched, "搜索「" + snippet + "」应命中摘要或标题含它的文章");
    }

    @Test
    void 搜索_不匹配任何文章_返回空列表() throws Exception {
        String json = mockMvc.perform(get("/api/news/list").param("q", "绝对不会存在的新闻标题xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<?> records = JsonPath.read(json, "$.data.records");
        assertEquals(0, records.size());
        Number total = JsonPath.read(json, "$.data.total");
        assertEquals(0, total.intValue(), "total 也必须按搜索条件统计");
    }

    @Test
    void 搜索_空关键字_等同不过滤() throws Exception {
        String all = mockMvc.perform(get("/api/news/list").param("size", "50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String blank = mockMvc.perform(get("/api/news/list").param("size", "50").param("q", "   "))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> allIds = JsonPath.read(all, "$.data.records[*].id");
        List<Integer> blankIds = JsonPath.read(blank, "$.data.records[*].id");
        assertEquals(allIds, blankIds, "空白关键字不应过滤掉文章");
    }
}
