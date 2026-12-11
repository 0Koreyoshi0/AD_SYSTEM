package com.adput.mall.ad;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 平台不可达时，列表仍返回本地缓存并标记 stale=true。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "adput.mall.platform-base-url=http://127.0.0.1:1")
class MallAdStaleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdRefMapper adRefMapper;

    @Test
    void listAd_平台不可达_返回缓存并标记stale() throws Exception {
        AdRef ref = new AdRef();
        ref.setMerchantId(1L);
        ref.setPlatformAdId(8888L + (System.currentTimeMillis() % 1000));
        ref.setTitle("缓存广告");
        ref.setStatus("ONLINE");
        ref.setSyncedAt(LocalDateTime.now().minusHours(2));
        adRefMapper.insert(ref);

        String body = "{\"username\":\"malladmin\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}";
        String loginJson = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loginJson, "$.data.token");

        mockMvc.perform(get("/api/mall/ad").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].stale").value(true));
    }
}
