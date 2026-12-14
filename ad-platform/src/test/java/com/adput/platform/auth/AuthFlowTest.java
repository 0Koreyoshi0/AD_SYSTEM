package com.adput.platform.auth;

import com.adput.platform.support.AdDbTestSupport;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 登录、JWT 鉴权与会员管理（RBAC）集成测试。依赖任务 3 的种子账号。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowTest extends AdDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    private String login(String username, String password) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    @Test
    void login_正确口令_返回token与角色() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"Admin@123\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.memberId").value(1));
    }

    @Test
    void login_错误口令_返回40101() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"wrong-password\"}";
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void me_无token_返回40101() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void me_过期token_返回40102() throws Exception {
        String expired = jwtService.sign(new LoginUser(1L, 1L, "ADMIN", "admin"), -1_000L);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40102));
    }

    @Test
    void register_非管理员_返回40301() throws Exception {
        String token = login("advertiser1", "Admin@123");
        String body = "{\"memberName\":\"测试媒体\",\"memberType\":\"MEDIA\",\"siteCode\":\"testmedia\"}";
        mockMvc.perform(post("/api/member/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void register_管理员成功_返回一次性appSecret且重复注册冲突() throws Exception {
        String token = login("admin", "Admin@123");
        String siteCode = "it" + System.currentTimeMillis() % 100000;
        String body = "{\"memberName\":\"集成测试媒体\",\"memberType\":\"MEDIA\",\"siteCode\":\"" + siteCode + "\"}";

        String created = mockMvc.perform(post("/api/member/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        String memberCode = JsonPath.read(created, "$.data.memberCode");
        String appSecret = JsonPath.read(created, "$.data.appSecret");
        assertFalse(memberCode.isBlank(), "memberCode 不应为空");
        assertFalse(appSecret.isBlank(), "appSecret 只在注册时返回一次，不应为空");

        mockMvc.perform(post("/api/member/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void page_管理员可查看会员分页() throws Exception {
        String token = login("admin", "Admin@123");
        mockMvc.perform(get("/api/member/page").param("page", "1").param("size", "10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.records").isArray());
    }
}
