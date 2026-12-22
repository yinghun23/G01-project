package com.g01.ticket.modules.ticket.query.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "工单状态变更日志")
public class StatusLogVO {

    private Long id;
    private Long ticketId;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String operatorName;
    private String operatorRole;
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
