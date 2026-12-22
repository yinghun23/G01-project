package com.g01.ticket.modules.ticket.query.vo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.g01.ticket.modules.ai.vo.SuggestionBriefVO;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "工单联表详情")
public class TicketDetailVO {

    private Long id;
    private String ticketNo;
    private String title;
    private String description;
    private String location;
    private Long categoryId;
    private String categoryName;
    private Integer priority;
    private Long reporterId;
    private String reporterName;
    @Schema(description = "提交人手机号，中间四位打码")
    private String reporterPhone;
    private Long assigneeId;
    private String assigneeName;
    @Schema(description = "处理人手机号，中间四位打码")
    private String assigneePhone;
    private String status;
    @Schema(description = "是否返回完整详情；false 表示当前用户非工单归属人，仅返回简略信息")
    private boolean fullDetail = true;
    private Integer reworkCount;
    private Integer score;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assignTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime acceptTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closeTime;
    private SuggestionBriefVO latestSuggestion;
    private List<RecordVO> records = new ArrayList<>();
    private List<StatusLogVO> statusLogs = new ArrayList<>();
}
