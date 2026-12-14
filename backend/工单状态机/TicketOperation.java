package modules.ticket;

/**
 * 工单操作：对应你负责的写接口动作，是流转矩阵里的"触发动作"一列。
 * 每个写接口只对应一个 Operation，状态机据此查表。
 */
public enum TicketOperation {

    SUBMIT("提交工单"),
    AI_SUGGEST("AI 分类与分派建议"),
    ADOPT("采纳 AI 建议"),
    REJECT("驳回 AI 建议"),
    ASSIGN("人工改派 / 派单"),
    ACCEPT("接单"),
    SUBMIT_RESULT("提交处理结果"),
    APPEND_RECORD("追加处理记录"),
    ACCEPTANCE_PASS("验收通过"),
    ACCEPTANCE_REJECT("验收不通过"),
    FORCE_CLOSE("强制关闭");

    private final String label;

    TicketOperation(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
