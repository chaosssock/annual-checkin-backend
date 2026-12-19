package com.annual.checkin;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 未签到名单接口（契约定义、曾漏实现）的 HTTP 层测试。 */
@SpringBootTest
@AutoConfigureMockMvc
class AbsentListIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;

    private String adminToken;

    @BeforeEach
    void setUp() {
        if (!StpUtil.isLogin()) StpUtil.login(1L, "admin");
        StpUtil.getSession().set("role", "admin");
        adminToken = StpUtil.getTokenValue();
    }

    @Test
    void 未签到名单_返回分页结构() throws Exception {
        String body = mvc.perform(get("/api/admin/checkins/absent")
                        .header("Authorization", adminToken)
                        .param("page", "1").param("size", "20"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode resp = objectMapper.readTree(body);
        assertEquals(0, resp.get("code").asInt(), "接口应存在且返回成功");
        JsonNode data = resp.get("data");
        assertTrue(data.has("total"), "缺少 total");
        assertTrue(data.has("items"), "缺少 items");
        assertTrue(data.get("items").isArray(), "items 应为数组");
    }
}
