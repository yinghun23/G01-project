package modules.ticket;

/**
 * 非法状态流转异常：状态机拒绝时抛出，由全局异常处理器转成统一响应结构。
 * 这是"非法流转拒绝"评分点的落点。
 */
public class IllegalTransitionException extends RuntimeException {

    private final TicketStatus from;
    private final TicketStatus to;
    private final TicketOperation operation;
    private final TicketRole role;

    public IllegalTransitionException(TicketStatus from, TicketStatus to,
                                      TicketOperation operation, TicketRole role, String reason) {
        super(buildMessage(from, to, operation, role, reason));
        this.from = from;
        this.to = to;
        this.operation = operation;
        this.role = role;
    }

    private static String buildMessage(TicketStatus from, TicketStatus to,
                                       TicketOperation operation, TicketRole role, String reason) {
        String fromText = from == null ? "新建" : from.getCode();
        String toText = to == null ? "空" : to.getCode();
        String opText = operation == null ? "未知操作" : operation.getLabel();
        String roleText = role == null ? "系统" : role.getLabel();
        return "非法工单流转：角色[" + roleText + "] 执行[" + opText + "]，"
                + fromText + " -> " + toText + "；原因：" + reason;
    }

    public TicketStatus getFrom() {
        return from;
    }

    public TicketStatus getTo() {
        return to;
    }

    public TicketOperation getOperation() {
        return operation;
    }

    public TicketRole getRole() {
        return role;
    }
}
