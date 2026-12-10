package com.g01.ticket.modules.master.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 工程师档案（主数据）。current_load 是冗余计数，与派单在同一事务内更新。
 */
@Data
@TableName("engineer")
public class Engineer {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String name;

    private String groupName;

    /** 技能编码，逗号分隔，如 AC,ELEC */
    private String skills;

    private Integer capacity;

    private Integer currentLoad;

    /** 1 在岗，0 离岗 */
    private Integer onDuty;

    private BigDecimal avgScore;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
