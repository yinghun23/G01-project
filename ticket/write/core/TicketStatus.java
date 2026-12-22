package com.g01.ticket.modules.ticket.write.core;

/** 工单状态，取值与 database/schema.sql 的 ticket.status 完全一致。 */
public enum TicketStatus {

    SUBMITTED("已提交", false),
    AI_SUGGESTED("AI建议", false),
    ASSIGNED("已派单", false),
    PROCESSING("处理中", false),
    CLOSED("已关闭", true);

    private final String label;
    private final boolean terminal;

    TicketStatus(String label, boolean terminal) {
        this.label = label;
        this.terminal = terminal;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return terminal;
    }

    public String getCode() {
        return name();
    }

    public static TicketStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (TicketStatus status : values()) {
            if (status.name().equalsIgnoreCase(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知工单状态：" + code);
    }
}
