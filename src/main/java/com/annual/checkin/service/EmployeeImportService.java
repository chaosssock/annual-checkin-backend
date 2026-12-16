package com.annual.checkin.service;

import com.alibaba.excel.EasyExcel;
import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.entity.Department;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.excel.EmployeeImportRow;
import com.annual.checkin.mapper.DepartmentMapper;
import com.annual.checkin.mapper.EmployeeMapper;
import com.annual.checkin.util.AesUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 名单导入：两步式（preview 只校验不落库 → commit 确认写入）。
 * 批次暂存于内存 ConcurrentHashMap，带 15 分钟 TTL，一次性使用。
 * 生产多实例部署时需把批次缓存换 Redis（本场景单实例，内存足够）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeImportService {

    private static final long BATCH_TTL_MS = 15 * 60 * 1000L;
    private static final Pattern PHONE = Pattern.compile("^1\\d{10}$");

    private final EmployeeMapper employeeMapper;
    private final DepartmentMapper departmentMapper;
    private final AesUtil aesUtil;

    /** batchToken → 批次数据 */
    private final ConcurrentHashMap<String, ImportBatch> batches = new ConcurrentHashMap<>();

    /** 预览结果。 */
    @Data
    public static class PreviewResult {
        private String batchToken;
        private int totalRows;
        private int validRows;
        private List<String> duplicateEmpNos = new ArrayList<>();
        private List<String> newDepartments = new ArrayList<>();
        private List<RowError> errors = new ArrayList<>();
        private List<Map<String, Object>> preview = new ArrayList<>();
    }

    @Data
    public static class RowError {
        private int rowNumber;
        private String reason;
        public RowError(int rowNumber, String reason) {
            this.rowNumber = rowNumber;
            this.reason = reason;
        }
    }

    /** commit 结果。 */
    @Data
    public static class CommitResult {
        private int inserted;
        private int updated;
        private int skipped;
        public CommitResult(int inserted, int updated, int skipped) {
            this.inserted = inserted;
            this.updated = updated;
            this.skipped = skipped;
        }
    }

    private static class ImportBatch {
        final long createdAt = System.currentTimeMillis();
        final List<EmployeeImportRow> rows;
        final Set<String> newDepartments;
        ImportBatch(List<EmployeeImportRow> rows, Set<String> newDepartments) {
            this.rows = rows;
            this.newDepartments = newDepartments;
        }
        boolean expired() { return System.currentTimeMillis() - createdAt > BATCH_TTL_MS; }
    }

    /** 第一步：解析 + 校验，不落库。 */
    public PreviewResult preview(Long eventId, MultipartFile file) {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!(filename.endsWith(".xlsx") || filename.endsWith(".xls") || filename.endsWith(".csv"))) {
            throw new BizException(ErrorCode.PARAM_ERROR, "仅支持 .xlsx / .xls / .csv 文件");
        }

        List<EmployeeImportRow> rows;
        try {
            rows = EasyExcel.read(file.getInputStream()).head(EmployeeImportRow.class)
                    .sheet().doReadSync();
        } catch (IOException e) {
            throw new BizException(ErrorCode.EMPTY_FILE);
        }
        if (rows == null || rows.isEmpty()) {
            throw new BizException(ErrorCode.EMPTY_FILE);
        }

        // 现有部门名
        Set<String> existingDepts = departmentMapper.selectList(
                        Wrappers.<Department>lambdaQuery().eq(Department::getEventId, eventId))
                .stream().map(Department::getName).collect(Collectors.toSet());
        // 现有工号
        Set<String> existingEmpNos = employeeMapper.selectList(
                        Wrappers.<Employee>lambdaQuery().eq(Employee::getEventId, eventId)
                                .select(Employee::getEmpNo))
                .stream().map(Employee::getEmpNo).collect(Collectors.toSet());

        PreviewResult result = new PreviewResult();
        result.setTotalRows(rows.size());
        Set<String> seenInFile = new HashSet<>();
        Set<String> newDepts = new LinkedHashSet<>();
        List<EmployeeImportRow> validRows = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            int rowNo = i + 2; // Excel 行号（含表头）
            EmployeeImportRow r = rows.get(i);
            String empNo = r.getEmpNo() == null ? "" : r.getEmpNo().trim();
            String name = r.getName() == null ? "" : r.getName().trim();
            String dept = r.getDept() == null ? "" : r.getDept().trim();
            String phone = r.getPhone() == null ? "" : r.getPhone().trim();

            String reason = null;
            if (empNo.isEmpty()) reason = "工号为空";
            else if (name.length() < 2 || name.length() > 20) reason = "姓名长度须 2–20 字";
            else if (!phone.isEmpty() && !PHONE.matcher(phone).matches()) reason = "手机号格式错误（须 11 位）";
            else if (dept.isEmpty()) reason = "部门为空";

            if (reason != null) {
                result.getErrors().add(new RowError(rowNo, reason));
                continue;
            }

            // 文件内重复（第二次及以后标记）
            if (!seenInFile.add(empNo)) {
                if (!result.getDuplicateEmpNos().contains(empNo)) {
                    result.getDuplicateEmpNos().add(empNo);
                }
                result.getErrors().add(new RowError(rowNo, "工号在文件内重复: " + empNo));
                continue;
            }

            // 规范化写回，commit 直接用
            r.setEmpNo(empNo);
            r.setName(name);
            r.setDept(dept);
            r.setPhone(phone);
            validRows.add(r);

            if (!existingDepts.contains(dept)) newDepts.add(dept);

            if (result.getPreview().size() < 50) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("rowNumber", rowNo);
                p.put("empNo", empNo);
                p.put("name", name);
                p.put("dept", dept);
                p.put("phone", phone.isEmpty() ? "" : mask(phone));
                p.put("isGuest", guest(r.getIsGuest()));
                result.getPreview().add(p);
            }
        }

        // 与库里已有工号重复的，也纳入提示（但允许 last_wins 更新）
        for (String empNo : seenInFile) {
            if (existingEmpNos.contains(empNo) && !result.getDuplicateEmpNos().contains(empNo)) {
                result.getDuplicateEmpNos().add(empNo);
            }
        }

        result.setValidRows(validRows.size());
        result.setNewDepartments(new ArrayList<>(newDepts));

        String token = UUID.randomUUID().toString().replace("-", "");
        batches.put(token, new ImportBatch(validRows, newDepts));
        result.setBatchToken(token);

        // 顺手清理过期批次
        batches.entrySet().removeIf(e -> e.getValue().expired());

        log.info("名单导入预览: eventId={}, 总行={}, 有效={}, 错误={}, token={}",
                eventId, rows.size(), validRows.size(), result.getErrors().size(), token);
        return result;
    }

    /** 第二步：确认写入。 */
    @Transactional(rollbackFor = Exception.class)
    public CommitResult commit(Long eventId, String batchToken, String duplicateStrategy) {
        ImportBatch batch = batches.get(batchToken);
        if (batch == null || batch.expired()) {
            throw new BizException(ErrorCode.BATCH_TOKEN_INVALID);
        }
        String strategy = duplicateStrategy == null ? "last_wins" : duplicateStrategy;
        if (!"last_wins".equals(strategy) && !"reject_all".equals(strategy)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "duplicateStrategy 仅支持 last_wins / reject_all");
        }

        // reject_all：若任何工号在库中已存在，整批拒绝
        Set<String> existingEmpNos = employeeMapper.selectList(
                        Wrappers.<Employee>lambdaQuery().eq(Employee::getEventId, eventId)
                                .select(Employee::getEmpNo))
                .stream().map(Employee::getEmpNo).collect(Collectors.toSet());
        if ("reject_all".equals(strategy)) {
            boolean anyExists = batch.rows.stream().anyMatch(r -> existingEmpNos.contains(r.getEmpNo()));
            if (anyExists) {
                throw new BizException(ErrorCode.PARAM_ERROR, "存在已入库工号，reject_all 策略下整批拒绝");
            }
        }

        // 自动创建缺失部门
        Map<String, Long> deptIdByName = departmentMapper.selectList(
                        Wrappers.<Department>lambdaQuery().eq(Department::getEventId, eventId))
                .stream().collect(Collectors.toMap(Department::getName, Department::getId, (a, b) -> a));
        for (String deptName : batch.newDepartments) {
            Department d = new Department();
            d.setEventId(eventId);
            d.setName(deptName);
            d.setSortOrder(999);
            departmentMapper.insert(d);
            deptIdByName.put(deptName, d.getId());
        }

        int inserted = 0, updated = 0, skipped = 0;
        for (EmployeeImportRow r : batch.rows) {
            Employee emp = employeeMapper.selectOne(Wrappers.<Employee>lambdaQuery()
                    .eq(Employee::getEventId, eventId).eq(Employee::getEmpNo, r.getEmpNo()).last("LIMIT 1"));
            if (emp == null) {
                Employee e = toEntity(eventId, r, deptIdByName);
                employeeMapper.insert(e);
                inserted++;
            } else if ("last_wins".equals(strategy)) {
                Employee e = toEntity(eventId, r, deptIdByName);
                e.setId(emp.getId());
                // 保留头像状态，避免重新导入清掉已审核头像
                e.setAvatarUrl(emp.getAvatarUrl());
                e.setAvatarStatus(emp.getAvatarStatus());
                employeeMapper.updateById(e);
                updated++;
            } else {
                skipped++;
            }
        }

        batches.remove(batchToken); // 一次性
        log.info("名单导入提交: eventId={}, 新增={}, 更新={}, 跳过={}", eventId, inserted, updated, skipped);
        return new CommitResult(inserted, updated, skipped);
    }

    private Employee toEntity(Long eventId, EmployeeImportRow r, Map<String, Long> deptIdByName) {
        Employee e = new Employee();
        e.setEventId(eventId);
        e.setEmpNo(r.getEmpNo());
        e.setName(r.getName());
        e.setDeptId(deptIdByName.get(r.getDept()));
        String phone = r.getPhone();
        if (phone != null && !phone.isEmpty()) {
            e.setPhoneEncrypted(aesUtil.encrypt(phone).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            e.setPhoneLast4(phone.substring(phone.length() - 4));
        } else {
            e.setPhoneLast4(null);
        }
        e.setEmail(r.getEmail() == null || r.getEmail().isBlank() ? null : r.getEmail().trim());
        e.setIsGuest(guest(r.getIsGuest()));
        e.setAvatarStatus("none");
        return e;
    }

    private static boolean guest(String v) {
        return v != null && ("1".equals(v.trim()) || "true".equalsIgnoreCase(v.trim())
                || "是".equals(v.trim()) || "yes".equalsIgnoreCase(v.trim()));
    }

    private static String mask(String phone) {
        return phone.length() >= 7 ? phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4) : phone;
    }
}
