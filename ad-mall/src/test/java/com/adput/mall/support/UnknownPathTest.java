package com.adput.mall.support;

import com.adput.mall.support.MallDbTestSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 未知路径应返回 404 + 40401。 */
@Tag("db")
@SpringBootTest
@AutoConfigureMockMvc
class UnknownPathTest extends MallDbTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unknownPath_返回404而不是500() throws Exception {
        mockMvc.perform(get("/api/public/products"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }
}
