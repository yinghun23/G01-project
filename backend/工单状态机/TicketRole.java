package modules.ticket;

/**
 * 工单流程涉及的角色。
 *
 * 说明：这里是状态机自用的最小角色集合，和队友的"用户/权限模块"角色标识
 * 一一对应即可（比如他们用数字 code，就把这里的 name() 做一个映射）。
 * 至少 3 种角色满足基线要求，这里列了 4 种。
 */
public enum TicketRole {

    REPORTER("提交人"),
    DISPATCHER("分派员"),
    ENGINEER("处理人"),
    ADMIN("管理员");

    private final String label;

    TicketRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
