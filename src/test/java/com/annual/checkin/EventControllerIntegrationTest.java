package com.annual.checkin;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.mapper.EventMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** 活动配置 GET/PUT 接口的 HTTP 层集成测试。 */
@SpringBootTest
@AutoConfigureMockMvc
class EventControllerIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired EventMapper eventMapper;
    @Autowired ObjectMapper objectMapper;

    private String adminToken;

    @BeforeEach
    void setUp() {
        if (!StpUtil.isLogin()) StpUtil.login(1L, "admin");
        StpUtil.getSession().set("role", "admin");
        adminToken = StpUtil.getTokenValue();
    }

    private JsonNode doGet(String token) throws Exception {
        String body = mvc.perform(get("/api/admin/event").header("Authorization", token))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    @Test
    void 活动配置_GET返回约定字段且不暴露密钥() throws Exception {
        JsonNode resp = doGet(adminToken);
        assertEquals(0, resp.get("code").asInt());
        JsonNode data = resp.get("data");
        for (String key : new String[]{"id", "name", "geoRadiusM", "geoAccuracyLimitM",
                "dynamicCodeEnabled", "wishAutoApprove", "guestCanLottery"}) {
            assertTrue(data.has(key), "缺少字段 " + key);
        }
        assertFalse(data.has("dynamicCodeSecret"), "不得向前端暴露 dynamicCodeSecret");
    }

    @Test
    void 活动配置_PUT部分更新并生效() throws Exception {
        String body = mvc.perform(put("/api/admin/event")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"测试晚会改名\",\"geoRadiusM\":800,\"wishAutoApprove\":true}"
                                .getBytes(StandardCharsets.UTF_8)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(0, objectMapper.readTree(body).get("code").asInt());

        JsonNode data = doGet(adminToken).get("data");
        assertEquals("测试晚会改名", data.get("name").asText());
        assertEquals(800, data.get("geoRadiusM").asInt());
        assertTrue(data.get("wishAutoApprove").asBoolean());

        // 复原，避免污染其他测试
        mvc.perform(put("/api/admin/event")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"2026 年度晚会\",\"geoRadiusM\":500,\"wishAutoApprove\":false}"
                        .getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void 活动配置_半径越界被拒() throws Exception {
        String body = mvc.perform(put("/api/admin/event")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"geoRadiusM\":10}"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.PARAM_ERROR.getCode(), objectMapper.readTree(body).get("code").asInt());
    }

    @Test
    void 活动配置_未登录被拒() throws Exception {
        JsonNode resp = doGet("");
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), resp.get("code").asInt());
    }
}
