package com.annual.checkin.controller;

import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.common.PageVO;
import com.annual.checkin.common.Result;
import com.annual.checkin.common.vo.CheckinAdminVO;
import com.annual.checkin.common.vo.EmployeeAdminVO;
import com.annual.checkin.mapper.AdminMapper2;
import com.annual.checkin.service.AuditService;
import com.annual.checkin.service.AuthService;
import com.annual.checkin.service.EmployeeImportService;
import com.annual.checkin.service.ExportService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** 后台：名单查询、导入、签到记录、导出。名单/导出仅 admin；签到记录 admin+staff 可读。 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class EmployeeAdminController {

    private final AdminMapper2 adminMapper;
    private final AuthService authService;
    private final EmployeeImportService importService;
    private final ExportService exportService;
    private final AuditService auditService;

    @GetMapping("/employees")
    public Result<PageVO<EmployeeAdminVO>> employees(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Boolean checkedIn,
            @RequestParam(required = false) Boolean isGuest,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdmin();
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 200);
        Long eventId = authService.currentEventId();
        long total = adminMapper.countEmployees(eventId, blankToNull(keyword), deptId, isGuest, checkedIn);
        List<EmployeeAdminVO> items = adminMapper.listEmployees(eventId, blankToNull(keyword), deptId,
                isGuest, checkedIn, (p - 1) * s, s);
        return Result.ok(PageVO.of(total, p, s, items));
    }

    @PostMapping("/employees/import/preview")
    public Result<EmployeeImportService.PreviewResult> importPreview(@RequestParam("file") MultipartFile file) {
        authService.requireAdmin();
        return Result.ok(importService.preview(authService.currentEventId(), file));
    }

    @PostMapping("/employees/import/commit")
    public Result<EmployeeImportService.CommitResult> importCommit(@RequestBody Map<String, Object> body) {
        authService.requireAdmin();
        String token = body.get("batchToken") == null ? null : body.get("batchToken").toString();
        if (token == null || token.isBlank()) {
            throw new com.annual.checkin.common.BizException(ErrorCode.PARAM_ERROR, "batchToken 必填");
        }
        String strategy = body.get("duplicateStrategy") == null ? null : body.get("duplicateStrategy").toString();
        EmployeeImportService.CommitResult r = importService.commit(
                authService.currentEventId(), token, strategy);
        auditService.record("IMPORT_COMMIT", "employees", r);
        return Result.ok(r);
    }

    @GetMapping("/checkins")
    public Result<PageVO<CheckinAdminVO>> checkins(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) String verifyMethod,
            @RequestParam(required = false) String source,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdminOrStaff();
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 200);
        Long eventId = authService.currentEventId();
        long total = adminMapper.countCheckins(eventId, blankToNull(keyword), deptId, verifyMethod, source);
        List<CheckinAdminVO> items = adminMapper.listCheckins(eventId, blankToNull(keyword), deptId,
                verifyMethod, source, (p - 1) * s, s);
        return Result.ok(PageVO.of(total, p, s, items));
    }

    /** 未签到名单（复用员工查询 checkedIn=false）。 */
    @GetMapping("/checkins/absent")
    public Result<PageVO<EmployeeAdminVO>> absent(
            @RequestParam(required = false) Long deptId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        authService.requireAdminOrStaff();
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 200);
        Long eventId = authService.currentEventId();
        long total = adminMapper.countEmployees(eventId, null, deptId, null, false);
        List<EmployeeAdminVO> items = adminMapper.listEmployees(eventId, null, deptId, null, false, (p - 1) * s, s);
        return Result.ok(PageVO.of(total, p, s, items));
    }

    @GetMapping("/export/checkins")
    public ResponseEntity<ByteArrayResource> exportCheckins(
            @RequestParam(defaultValue = "true") boolean maskPhone, HttpServletRequest http) {
        String role = authService.requireAdminOrStaff();
        if (!maskPhone && !"admin".equals(role)) {
            // staff 不允许导出完整手机号
            throw new com.annual.checkin.common.BizException(ErrorCode.FORBIDDEN);
        }
        byte[] bytes = exportService.exportCheckins(authService.currentEventId(), maskPhone);
        auditService.record("EXPORT_CHECKINS", "checkins",
                Map.of("maskPhone", maskPhone), http.getRemoteAddr());
        return xlsx(bytes, "签到明细");
    }

    @GetMapping("/export/absent")
    public ResponseEntity<ByteArrayResource> exportAbsent(
            @RequestParam(defaultValue = "true") boolean maskPhone, HttpServletRequest http) {
        String role = authService.requireAdminOrStaff();
        if (!maskPhone && !"admin".equals(role)) {
            throw new com.annual.checkin.common.BizException(ErrorCode.FORBIDDEN);
        }
        byte[] bytes = exportService.exportAbsent(authService.currentEventId(), maskPhone);
        auditService.record("EXPORT_ABSENT", "absent", Map.of("maskPhone", maskPhone), http.getRemoteAddr());
        return xlsx(bytes, "未签到名单");
    }

    @GetMapping("/export/departments")
    public ResponseEntity<ByteArrayResource> exportDepartments(HttpServletRequest http) {
        authService.requireAdmin();
        byte[] bytes = exportService.exportDepartments(authService.currentEventId());
        auditService.record("EXPORT_DEPARTMENTS", "departments", null, http.getRemoteAddr());
        return xlsx(bytes, "部门统计");
    }

    private ResponseEntity<ByteArrayResource> xlsx(byte[] bytes, String name) {
        String encoded = URLEncoder.encode(name + ".xlsx", StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encoded + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(bytes.length)
                .body(new ByteArrayResource(bytes));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
