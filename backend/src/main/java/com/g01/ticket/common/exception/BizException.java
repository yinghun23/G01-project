package com.g01.ticket.common.exception;

import com.g01.ticket.common.result.ResultCode;
import lombok.Getter;

/**
 * 业务异常：由 Service 层主动抛出，表示"可以预期"的失败。
 * 与系统异常的区别：系统异常表示代码/环境出问题，业务异常表示规则不允许。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        super(message);
        this.code = ResultCode.BIZ_ERROR.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }
}
