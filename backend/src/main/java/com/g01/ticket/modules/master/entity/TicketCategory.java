package com.g01.ticket.modules.master.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单分类（主数据）。keywords 供分派建议引擎做文本匹配。
 */
@Data
@TableName("ticket_category")
public class TicketCategory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;

    private String name;

    private String defaultGroup;

    /** 承诺处理时长（小时） */
    private Integer slaHours;

    /** 匹配关键词，逗号分隔 */
    private String keywords;

    private Integer sortNo;

    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
