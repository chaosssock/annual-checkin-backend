package com.annual.checkin.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 导出 Excel 行：签到明细 / 未签到名单共用（缺失字段留空）。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeExportRow {

    @ExcelProperty("工号")
    @ColumnWidth(14)
    private String empNo;

    @ExcelProperty("姓名")
    @ColumnWidth(12)
    private String name;

    @ExcelProperty("部门")
    @ColumnWidth(14)
    private String dept;

    @ExcelProperty("手机号")
    @ColumnWidth(16)
    private String phone;

    @ExcelProperty("是否外部嘉宾")
    @ColumnWidth(12)
    private String isGuest;

    @ExcelProperty("签到时间")
    @ColumnWidth(22)
    private String checkedAt;

    @ExcelProperty("校验方式")
    @ColumnWidth(12)
    private String verifyMethod;

    @ExcelProperty("来源")
    @ColumnWidth(10)
    private String source;

    @ExcelProperty("距离(米)")
    @ColumnWidth(12)
    private String geoDistance;

    @ExcelProperty("操作人")
    @ColumnWidth(12)
    private String operator;

    @ExcelProperty("备注")
    @ColumnWidth(20)
    private String remark;
}
