package com.g01.ticket.modules.ticket.query.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "工单列表项")
public class TicketListItemVO {

    private Long id;
    private String ticketNo;
    private String title;
    private Long categoryId;
    private String categoryName;
    private Integer priority;
    private String status;
    private Long reporterId;
    private String reporterName;
    private Long assigneeId;
    private String assigneeName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
