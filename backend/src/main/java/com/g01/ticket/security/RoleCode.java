package com.g01.ticket.security;

import lombok.Getter;

/**
 * 角色枚举。与数据库 sys_user.role_code 一一对应。
 */
@Getter
public enum RoleCode {

    REPORTER("提交人"),
    ENGINEER("工程师"),
    DISPATCHER("调度员");

    private final String label;

    RoleCode(String label) {
        this.label = label;
    }

    public static RoleCode of(String code) {
        if (code == null) {
            return null;
        }
        for (RoleCode role : values()) {
            if (role.name().equalsIgnoreCase(code)) {
                return role;
            }
        }
        return null;
    }
}
