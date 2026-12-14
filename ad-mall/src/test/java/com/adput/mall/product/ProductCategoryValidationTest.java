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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商品类目必须真实存在：曾经允许把商品挂到 categoryId=9999（不存在的类目）上，
 * 导致后续按类目聚合广告、定向都取不到数据。
 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ProductCategoryValidationTest extends MallDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    private String merchantToken() throws Exception {
        String json = mockMvc.perform(post("/api/mall/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"malladmin\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    private String body(String name, long categoryId) {
        return "{\"name\":\"" + name + "\",\"categoryId\":" + categoryId + ",\"keywords\":\"测试\","
                + "\"price\":10.00,\"coverUrl\":\"https://picsum.photos/seed/x/100/100\",\"status\":1}";
    }

    @Test
    void create_类目不存在_返回参数错误() throws Exception {
        String name = "类目校验创建" + System.nanoTime();
        String json = mockMvc.perform(post("/api/mall/product")
                        .header("Authorization", "Bearer " + merchantToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, 999999L)))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertEquals(40001, (int) JsonPath.read(json, "$.code"), "类目不存在应拒绝创建：" + json);
    }

    @Test
    void update_类目不存在_返回参数错误() throws Exception {
        String token = merchantToken();
        String name = "类目校验更新" + System.nanoTime();
        String created = mockMvc.perform(post("/api/mall/product")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, 4L)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.data.id")).longValue();

        String json = mockMvc.perform(put("/api/mall/product/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, 999999L)))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertEquals(40001, (int) JsonPath.read(json, "$.code"), "类目不存在应拒绝修改：" + json);
    }
}
