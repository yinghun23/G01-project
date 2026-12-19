package com.g01.ticket.modules.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户注册审核留痕：工程师注册后由调度员通过或拒绝，每次操作都落一条记录。 */
@Data
@TableName("sys_user_audit_log")
public class SysUserAuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 被审核用户 sys_user.id */
    private Long userId;

    private String username;

    /** 审核人 sys_user.id */
    private Long operatorId;

    private String operatorName;

    /** APPROVE 通过 / REJECT 拒绝 */
    private String action;

    /** 拒绝原因或备注 */
    private String reason;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
