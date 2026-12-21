package com.adput.video.auth;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
