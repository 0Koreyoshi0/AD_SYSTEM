package com.adput.video.feed;

import com.adput.video.auth.ViewerAuthController;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 短视频站观众注册：账号唯一、BCrypt 存口令、注册后可直接登录。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ViewerRegisterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ViewerAuthController.ViewerMapper viewerMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM reader WHERE username LIKE 'reg%'");
    }

    private String registerJson(String body) throws Exception {
        return mockMvc.perform(post("/api/viewer/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void register_成功_写入reader表并可登录() throws Exception {
        String username = "regv" + (System.currentTimeMillis() % 1000000);
        String json = registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\",\"nickname\":\"新观众\"}");
        assertNotNull(viewerMapper.selectByUsername(username), "应写入 reader 表");
        assertTrue(JsonPath.read(json, "$.data.token") != null, "注册后应返回 token");

        mockMvc.perform(post("/api/viewer/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void register_重复账号_返回40901() throws Exception {
        String username = "regd" + (System.currentTimeMillis() % 1000000);
        registerJson("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\"}");
        mockMvc.perform(post("/api/viewer/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void register_口令太短_返回40001() throws Exception {
        String username = "regs" + (System.currentTimeMillis() % 1000000);
        mockMvc.perform(post("/api/viewer/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        assertTrue(viewerMapper.selectByUsername(username) == null, "校验失败不应写入");
    }

    @Test
    void register_账号为空_返回40001() throws Exception {
        mockMvc.perform(post("/api/viewer/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"  \",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }
}


