package com.g01.ticket.modules.ticket.query.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "工单处理记录")
public class RecordVO {

    private Long id;
    private Long ticketId;
    private String action;
    private Long operatorId;
    private String operatorName;
    private String content;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
