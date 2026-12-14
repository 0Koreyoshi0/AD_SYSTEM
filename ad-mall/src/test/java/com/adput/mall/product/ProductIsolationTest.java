package com.adput.mall.product;

import com.adput.mall.support.MallDbTestSupport;

import com.adput.mall.auth.Merchant;
import com.adput.mall.auth.MerchantMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 商品隔离：商家只能动自己的商品；下架商品对消费者不可见。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class ProductIsolationTest extends MallDbTestSupport {

    private static final String DEMO_HASH = "$2a$10$ppHBk1Dr6Qg3o0hZKEzpx.9bYlTONFOYyUG1l/R4ZauAuLnnTcemG";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MerchantMapper merchantMapper;

    @Autowired
    private ProductMapper productMapper;

    private String loginMerchant(String username) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"Admin@123\",\"userType\":\"MERCHANT\"}";
        String json = mockMvc.perform(post("/api/mall/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.token");
    }

    @Test
    void product_商家只能操作自己的商品() throws Exception {
        String username = "other" + (System.currentTimeMillis() % 1000000);
        Merchant other = new Merchant();
        other.setMerchantName("另一家店");
        other.setUsername(username);
        other.setPasswordHash(DEMO_HASH);
        other.setStatus(1);
        merchantMapper.insert(other);

        String token = loginMerchant(username);
        String body = "{\"name\":\"越权改名\",\"categoryId\":1,\"price\":9.99,\"status\":1}";
        mockMvc.perform(put("/api/mall/product/1")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void product_同一商家重复商品名_返回40901() throws Exception {
        String token = loginMerchant("malladmin");
        Product existing = productMapper.selectById(3L);
        String body = "{\"name\":\"" + existing.getName() + "\",\"categoryId\":6,\"price\":99.00,\"status\":1}";
        mockMvc.perform(post("/api/mall/product")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
    }

    @Test
    void product_下架商品不出现在消费者列表() throws Exception {
        Product product = productMapper.selectById(5L);
        Integer originalStatus = product.getStatus();
        product.setStatus(0);
        productMapper.updateById(product);
        try {
            String json = mockMvc.perform(get("/api/public/product").param("page", "1").param("size", "50"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andReturn().getResponse().getContentAsString();
            List<Integer> ids = JsonPath.read(json, "$.data.records[*].id");
            assertFalse(ids.contains(5), "下架商品不应出现在消费者列表");

            mockMvc.perform(get("/api/public/product/5"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(40401));
        } finally {
            product.setStatus(originalStatus);
            productMapper.updateById(product);
        }
    }

    @Test
    void category_公开接口无需登录() throws Exception {
        String json = mockMvc.perform(get("/api/public/category"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> count = JsonPath.read(json, "$.data");
        assertTrue(count.size() >= 9, "类目至少 9 个");
    }
}
