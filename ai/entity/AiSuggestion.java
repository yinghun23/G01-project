package com.g01.ticket.modules.ai.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

@Data
@TableName("ai_suggestion")
public class AiSuggestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long suggestedCategoryId;
    private Long suggestedEngineerId;
    private BigDecimal confidence;
    private String reason;
    private Integer adopted;
    private String rejectReason;
    private LocalDateTime createdAt;
}
