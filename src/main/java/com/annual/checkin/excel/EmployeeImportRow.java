package com.annual.checkin.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 名单导入 Excel 行映射。表头与模拟名单一致：工号/姓名/部门/手机号/邮箱/是否外部嘉宾。 */
@Data
public class EmployeeImportRow {

    @ExcelProperty("工号")
    private String empNo;

    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("部门")
    private String dept;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("邮箱")
    private String email;

    @ExcelProperty("是否外部嘉宾")
    private String isGuest;
}
