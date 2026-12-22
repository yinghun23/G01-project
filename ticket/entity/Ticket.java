package com.g01.ticket.modules.ticket.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import lombok.Data;

/**
 * 工单主表实体。C 部分只读取该实体，B 部分写工单时复用。
 * 与仓库 database/schema.sql 的 ticket 表保持一致。
 */
@Data
@TableName("ticket")
public class Ticket {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String location;
    private Long categoryId;
    private Integer priority;
    private Long reporterId;
    private Long assigneeId;
    private String status;
    private Integer reworkCount;

    /** 验收评分 1-5：提交人验收时打分，用于重算 engineer.avg_score */
    private Integer score;
    private String requestId;

    @Version
    private Integer version;
    private LocalDateTime submitTime;
    private LocalDateTime assignTime;
    private LocalDateTime acceptTime;
    private LocalDateTime finishTime;
    private LocalDateTime closeTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
