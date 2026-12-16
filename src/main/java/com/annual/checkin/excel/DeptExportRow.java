package com.annual.checkin.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 部门统计导出行。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeptExportRow {
    @ExcelProperty("部门")
    @ColumnWidth(16)
    private String dept;

    @ExcelProperty("应到")
    @ColumnWidth(10)
    private Integer expected;

    @ExcelProperty("实到")
    @ColumnWidth(10)
    private Integer arrived;

    @ExcelProperty("实到率")
    @ColumnWidth(12)
    private String rate;
}
