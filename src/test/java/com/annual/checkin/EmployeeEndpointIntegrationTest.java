package com.annual.checkin;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.entity.SensitiveWord;
import com.annual.checkin.entity.Wish;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.mapper.SensitiveWordMapper;
import com.annual.checkin.mapper.WishMapper;
import com.annual.checkin.service.StaffService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** 员工端三个新接口的 HTTP 层集成测试：核验码、头像上传、祝福语。 */
@SpringBootTest
@AutoConfigureMockMvc
class EmployeeEndpointIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EmployeeMapper employeeMapper;
    @Autowired WishMapper wishMapper;
    @Autowired SensitiveWordMapper sensitiveWordMapper;
    @Autowired StaffService staffService;

    private static final Long EMP_ID = 1L;
    private static final Long EVENT_ID = 1L;
    private String empToken;

    /** MockMvc 请求不继承测试线程的 Sa-Token 上下文，需显式带 token。 */
    private MockHttpServletRequestBuilder asEmp(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", empToken);
    }

    @BeforeEach
    void setUp() {
        if (!StpUtil.isLogin()) StpUtil.login(EMP_ID, "emp");
        empToken = StpUtil.getTokenValue();
        StpUtil.getSession().set("role", "emp");
        wishMapper.delete(Wrappers.<Wish>lambdaQuery());
        sensitiveWordMapper.delete(Wrappers.<SensitiveWord>lambdaQuery());
        Employee reset = new Employee();
        reset.setId(EMP_ID);
        reset.setAvatarUrl(null);
        reset.setAvatarStatus("none");
        employeeMapper.updateById(reset);
    }

    // ---------- 核验码 ----------

    @Test
    void 核验码_两个路径均可访问且能被staff校验() throws Exception {
        for (String path : new String[]{"/api/checkin/code", "/api/checkin/qrcode"}) {
            String body = mvc.perform(asEmp(get(path))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode data = json.readTree(body).get("data");
            assertEquals(0, json.readTree(body).get("code").asInt());
            String code = data.get("qrContent").asText();
            assertNotNull(data.get("expireAt").asText());
            // 端到端：员工拿到的码，staff 端能验过
            StpUtil.getSession().set("role", "staff");
            String verifyBody = mvc.perform(asEmp(get("/api/staff/verify").param("code", code)))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertEquals(0, json.readTree(verifyBody).get("code").asInt(), path + " 签发的码应被 staff 接受");
            assertEquals("E10001", json.readTree(verifyBody).get("data").get("empNo").asText());
            StpUtil.getSession().set("role", "emp");
        }
    }

    @Test
    void 核验码_未登录被拒() throws Exception {
        StpUtil.logout();
        String body = mvc.perform(get("/api/checkin/code")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), json.readTree(body).get("code").asInt());
    }

    // ---------- 头像上传 ----------

    @Test
    void 头像上传_成功重编码并置pending() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes());
        String body = mvc.perform(asEmp(multipart("/api/avatar/upload").file(file)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode node = json.readTree(body);
        assertEquals(0, node.get("code").asInt());
        String url = node.get("data").get("avatarUrl").asText();
        assertTrue(url.startsWith("/avatars/"));
        assertEquals("pending", node.get("data").get("avatarStatus").asText());

        Employee emp = employeeMapper.selectById(EMP_ID);
        assertEquals(url, emp.getAvatarUrl());
        assertEquals("pending", emp.getAvatarStatus());
        // 静态资源可访问
        mvc.perform(get(url)).andExpect(r -> assertEquals(200, r.getResponse().getStatus()));
    }

    @Test
    void 头像上传_错误类型被拒() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.gif", "image/gif", "xxx".getBytes());
        String body = mvc.perform(asEmp(multipart("/api/avatar/upload").file(file)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.BAD_FILE_TYPE.getCode(), json.readTree(body).get("code").asInt());
    }

    @Test
    void 头像上传_超大文件被拒() throws Exception {
        byte[] big = new byte[(int) (5L * 1024 * 1024) + 1];
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", big);
        String body = mvc.perform(asEmp(multipart("/api/avatar/upload").file(file)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.FILE_TOO_LARGE.getCode(), json.readTree(body).get("code").asInt());
    }

    @Test
    void 头像撤销_清空状态() throws Exception {
        Employee up = new Employee();
        up.setId(EMP_ID);
        up.setAvatarUrl("/avatars/x.jpg");
        up.setAvatarStatus("approved");
        employeeMapper.updateById(up);
        String body = mvc.perform(asEmp(delete("/api/avatar"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(0, json.readTree(body).get("code").asInt());
        Employee emp = employeeMapper.selectById(EMP_ID);
        assertNull(emp.getAvatarUrl());
        assertEquals("none", emp.getAvatarStatus());
    }

    // ---------- 祝福语 ----------

    @Test
    void 祝福语_未提交返回null_提交覆盖后再查() throws Exception {
        String empty = mvc.perform(asEmp(get("/api/wishes/me"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(json.readTree(empty).get("data").isNull());

        String submit = mvc.perform(asEmp(put("/api/wishes/me")
                        .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
                        .content("{\"content\":\"  新年快乐，万事如意  \"}".getBytes(StandardCharsets.UTF_8))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode node = json.readTree(submit);
        assertEquals(0, node.get("code").asInt());
        assertEquals("pending", node.get("data").get("status").asText());

        String mine = mvc.perform(asEmp(get("/api/wishes/me"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = json.readTree(mine).get("data");
        assertEquals("新年快乐，万事如意", data.get("content").asText(), "trim 后入库");
        assertNotNull(data.get("createdAt").asText());

        // 覆盖提交：仍是个人一条，内容更新
        mvc.perform(asEmp(put("/api/wishes/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"第二条祝福\"}")));
        String again = mvc.perform(asEmp(get("/api/wishes/me"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals("第二条祝福", json.readTree(again).get("data").get("content").asText());
        assertEquals(1, wishMapper.selectCount(Wrappers.<Wish>lambdaQuery()
                .eq(Wish::getEventId, EVENT_ID).eq(Wish::getEmployeeId, EMP_ID)));
    }

    @Test
    void 祝福语_敏感词命中被拒且不落库() throws Exception {
        SensitiveWord sw = new SensitiveWord();
        sw.setWord("敏感词XYZ");
        sw.setEnabled(true);
        sensitiveWordMapper.insert(sw);

        String body = mvc.perform(asEmp(put("/api/wishes/me")
                        .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
                        .content("{\"content\":\"这里有一个敏感词XYZ字样\"}".getBytes(StandardCharsets.UTF_8))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.SENSITIVE_CONTENT.getCode(), json.readTree(body).get("code").asInt());
        assertEquals(0, wishMapper.selectCount(Wrappers.lambdaQuery()));
    }

    @Test
    void 祝福语_超长与空内容被拒() throws Exception {
        String tooLong = "x".repeat(201);
        String body = mvc.perform(asEmp(put("/api/wishes/me").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("content", tooLong)))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.PARAM_ERROR.getCode(), json.readTree(body).get("code").asInt());

        String empty = mvc.perform(asEmp(put("/api/wishes/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"   \"}")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(ErrorCode.PARAM_ERROR.getCode(), json.readTree(empty).get("code").asInt());
    }

    private static byte[] pngBytes() throws Exception {
        BufferedImage img = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 400, 300);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
