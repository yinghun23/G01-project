package com.g01.ticket.modules.ticket.write.core;

/** 非法状态流转 / 越权异常，核心层抛出，适配层转成 A 的 BizException。 */
public class IllegalTransitionException extends RuntimeException {

    private final String from;
    private final String to;
    private final String operation;
    private final String reason;

    public IllegalTransitionException(TicketStatus from, TicketStatus to,
                                      TicketOperation operation, String reason) {
        super(reason);
        this.from = from == null ? "NEW" : from.getCode();
        this.to = to == null ? "-" : to.getCode();
        this.operation = operation == null ? "-" : operation.getCode();
        this.reason = reason;
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }

    public String getOperation() {
        return operation;
    }

    public String getReason() {
        return reason;
    }
}
