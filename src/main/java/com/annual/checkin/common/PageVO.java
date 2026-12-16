package com.annual.checkin.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 统一分页响应，对应 OpenAPI 的 PageResult。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageVO<T> {
    private long total;
    private int page;
    private int size;
    private List<T> items;

    public static <T> PageVO<T> of(long total, int page, int size, List<T> items) {
        return new PageVO<>(total, page, size, items);
    }
}
