package com.annual.checkin.service;

import com.alibaba.excel.EasyExcel;
import com.annual.checkin.common.vo.CheckinAdminVO;
import com.annual.checkin.common.vo.DeptStatVO;
import com.annual.checkin.common.vo.EmployeeAdminVO;
import com.annual.checkin.excel.DeptExportRow;
import com.annual.checkin.excel.EmployeeExportRow;
import com.annual.checkin.mapper.AdminMapper2;
import com.annual.checkin.util.AesUtil;
import com.annual.checkin.util.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Excel 导出：签到明细 / 未签到名单 / 部门统计。 */
@Service
@RequiredArgsConstructor
public class ExportService {

    private final AdminMapper2 adminMapper;
    private final StatsService statsService;
    private final AesUtil aesUtil;

    /** maskPhone=true 时脱敏；false 时解密完整手机号（调用方需确保 admin 权限并写审计）。 */
    public byte[] exportCheckins(Long eventId, boolean maskPhone) {
        List<CheckinAdminVO> rows = adminMapper.exportCheckins(eventId);
        List<EmployeeExportRow> excel = rows.stream().map(c -> new EmployeeExportRow(
                c.getEmpNo(), c.getName(), c.getDeptName(),
                phone(c.getPhoneEncrypted(), c.getPhoneLast4(), maskPhone),
                c.getIsGuest() == null ? "" : (c.getIsGuest() ? "是" : "否"),
                TimeUtil.iso(c.getCheckedAt()), c.getVerifyMethod(), c.getSource(),
                c.getGeoDistanceM() == null ? "" : String.valueOf(c.getGeoDistanceM()),
                c.getOperatorName() == null ? "" : c.getOperatorName(),
                c.getRemark() == null ? "" : c.getRemark()
        )).toList();
        return toXlsx(excel, EmployeeExportRow.class);
    }

    public byte[] exportAbsent(Long eventId, boolean maskPhone) {
        List<EmployeeAdminVO> rows = adminMapper.exportAbsent(eventId);
        List<EmployeeExportRow> excel = rows.stream().map(e -> new EmployeeExportRow(
                e.getEmpNo(), e.getName(), e.getDeptName(),
                phone(e.getPhoneEncrypted(), e.getPhoneLast4(), maskPhone),
                e.getIsGuest() == null ? "" : (e.getIsGuest() ? "是" : "否"),
                "", "", "", "", "", ""
        )).toList();
        return toXlsx(excel, EmployeeExportRow.class);
    }

    public byte[] exportDepartments(Long eventId) {
        List<DeptStatVO> stats = statsService.departments(eventId);
        List<DeptExportRow> excel = stats.stream().map(d -> new DeptExportRow(
                d.getName(), (int) d.getExpected(), (int) d.getArrived(),
                Math.round(d.getRate() * 100) + "%"
        )).toList();
        return toXlsx(excel, DeptExportRow.class);
    }

    /** 手机号：脱敏用后4位占位；完整则用 AES 解密，失败回退到脱敏。 */
    private String phone(byte[] encrypted, String last4, boolean mask) {
        if (mask) {
            return last4 == null || last4.isEmpty() ? "" : "****" + last4;
        }
        String plain = encrypted == null ? null : aesUtil.decrypt(new String(encrypted, StandardCharsets.UTF_8));
        return plain != null ? plain : (last4 == null ? "" : "****" + last4);
    }

    private <T> byte[] toXlsx(List<T> rows, Class<T> clazz) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, clazz).sheet("数据").doWrite(rows);
        return out.toByteArray();
    }
}
