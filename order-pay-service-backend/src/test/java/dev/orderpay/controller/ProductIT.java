package dev.orderpay.controller;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.orderpay.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ProductIT {

    @Autowired MockMvc mvc;

    /** 商品列表公开可读，并带上 V5 的展示字段。 */
    @Test
    void listIsPublicAndIncludesDisplayFields() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[*].tagline", everyItem(not(emptyString()))))
                .andExpect(jsonPath("$[?(@.name == 'Starter Plan (monthly)')].tier").value(1))
                .andExpect(jsonPath("$[?(@.name == 'Pro Plan (monthly)')].tier").value(2))
                .andExpect(jsonPath("$[?(@.name == 'Pro Plan (monthly)')].kind").value("PLAN"))
                .andExpect(jsonPath("$[?(@.name == 'Pro Plan (monthly)')].quotaText").value("每天约 300 次对话"))
                .andExpect(jsonPath("$[?(@.name == 'Team Plan (monthly)')].tier").value(3))
                .andExpect(jsonPath("$[?(@.name == 'Onboarding Session')].kind").value("ADDON"))
                .andExpect(jsonPath("$[?(@.name == 'Onboarding Session')].tier").value((Object) null))
                .andExpect(jsonPath("$[?(@.name == 'Pro Plan (monthly)')].features[0]").value("标准模型和高级模型"));
    }
}
