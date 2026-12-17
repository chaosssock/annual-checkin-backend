package com.annual.checkin.common;

import lombok.Getter;

/**
 * 错误码，与 OpenAPI 契约一致。
 */
@Getter
public enum ErrorCode {

    PARAM_ERROR(40001, "参数校验失败"),
    UNAUTHORIZED(40101, "未登录或登录态失效"),
    FORBIDDEN(40301, "无权限"),
    RATE_LIMIT(42901, "操作过于频繁，请稍后再试"),
    SERVER_ERROR(50001, "服务端异常"),

    // 业务错误
    LOGIN_FAILED(40010, "工号或姓名不正确"),
    NOT_IN_TIME_WINDOW(40011, "当前不在签到时间范围内"),
    NEED_DYNAMIC_CODE(40012, "请输入大屏上的 4 位动态码"),
    BAD_DYNAMIC_CODE(40013, "动态码不正确或已过期，请重新输入"),
    WRONG_PASSWORD(40014, "账号或密码不正确"),
    ACCOUNT_DISABLED(40015, "账号已停用"),

    // 名单 / 补签 / 审核 / 抽奖
    BATCH_TOKEN_INVALID(40020, "导入批次已失效，请重新上传"),
    EMPTY_FILE(40021, "文件内容为空或格式不正确"),
    ALREADY_CHECKED_IN(40022, "该员工已签到，无需补签"),
    LOTTERY_NO_QUOTA(40023, "该奖项名额已用完或候选池为空"),
    PRIZE_HAS_WINNERS(40024, "该奖项已有中奖记录，不可删除"),
    AUDIT_FAILED(40025, "审核失败，状态已变更"),

    // 头像 / 祝福语
    BAD_FILE_TYPE(40026, "仅支持 JPG / PNG / WEBP 图片"),
    FILE_TOO_LARGE(40027, "图片大小不能超过 5MB"),
    BAD_IMAGE(40028, "图片内容无法识别，请重新选择"),
    SENSITIVE_CONTENT(40029, "内容包含敏感词，请修改后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
