package com.g01.ticket.common.result;

import lombok.Getter;

/**
 * 统一错误码。
 * 编码段位：200 成功 / 400 参数 / 401 未认证 / 403 越权 / 404 不存在 / 1000 业务规则 / 500 系统异常
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    PARAM_ERROR(400, "参数校验失败"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权访问该资源"),
    NOT_FOUND(404, "资源不存在"),
    BIZ_ERROR(1000, "业务处理失败"),
    SYSTEM_ERROR(500, "系统繁忙，请稍后重试");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
