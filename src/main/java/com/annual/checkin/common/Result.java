package com.annual.checkin.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应包装。对应 OpenAPI 的 { code, message, data }。
 */
@Data
public class Result<T> implements Serializable {

    private int code;
    private String message;
    /** data 允许为 null（如「我的祝福语」未提交），必须随响应返回，不能被全局 non_null 过滤。 */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    private T data;

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 0;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        return r;
    }
}
