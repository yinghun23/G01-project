package com.g01.ticket.modules.notify.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 站内通知：派单、完工、验收、返工、回收、审核结果与 SLA 超时预警。 */
@Data
@TableName("sys_notification")
public class SysNotification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 事件类型：TASK_ASSIGNED / RESULT_READY / ACCEPTED / REWORK / RECALL / PENDING_USER / AUDIT_RESULT / OVERDUE 等 */
    private String type;

    private String title;

    private String content;

    private Long ticketId;

    /** 1 已读，0 未读 */
    private Integer isRead;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
