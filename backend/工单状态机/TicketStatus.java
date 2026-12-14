package modules.ticket;

/**
 * 工单状态枚举：5 状态主流程的唯一事实来源。
 * 任何状态值都从这里取，禁止在代码里写状态字符串字面量。
 */
public enum TicketStatus {

    SUBMITTED("SUBMITTED", "已提交：用户提交工单，等待 AI 分类与分派建议"),
    AI_SUGGESTED("AI_SUGGESTED", "AI 建议：已生成分派建议，等待人工确认"),
    ASSIGNED("ASSIGNED", "已派单：已指定处理人，等待接单"),
    PROCESSING("PROCESSING", "处理中：处理人已接单，可提交结果或验收"),
    CLOSED("CLOSED", "已关闭：终态，不再流转");

    private final String code;
    private final String description;

    TicketStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTerminal() {
        return this == CLOSED;
    }

    public static TicketStatus fromCode(String code) {
        for (TicketStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知工单状态: " + code);
    }
}
