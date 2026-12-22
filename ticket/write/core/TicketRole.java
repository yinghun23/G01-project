package com.g01.ticket.modules.ticket.write.core;

/**
 * 角色，与 A 的 com.g01.ticket.security.RoleCode 一一对应。
 * 核心层保留自己的枚举以保持零依赖；Controller 层把 RoleCode 映射过来。
 * 注意：A 的真实工程只有 3 种角色，没有 ADMIN，强制关闭由 DISPATCHER 执行。
 */
public enum TicketRole {

    REPORTER("提交人"),
    ENGINEER("工程师"),
    DISPATCHER("调度员");

    private final String label;

    TicketRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getCode() {
        return name();
    }

    public static TicketRole fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (TicketRole role : values()) {
            if (role.name().equalsIgnoreCase(code)) {
                return role;
            }
        }
        return null;
    }
}
