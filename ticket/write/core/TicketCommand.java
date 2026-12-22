package com.g01.ticket.modules.ticket.write.core;

import java.util.List;

/** 统一写命令。字段对齐真实 schema：categoryId / location / priority(Integer)。 */
public final class TicketCommand {

    private TicketOperation operation;
    private Long ticketId;
    private String requestId;
    private TicketRole role;
    private Long operatorId;

    private String title;
    private String description;
    private String location;
    private Long categoryId;
    private Integer priority;

    private Long targetId;   // 派单目标工程师 userId 或 AI 建议 engineerId
    private String reason;   // 驳回/验收不通过原因 → 写状态日志 remark
    private String content;  // 处理结果/追加记录内容 → 写 ticket_record.content

    public TicketOperation getOperation() { return operation; }
    public void setOperation(TicketOperation operation) { this.operation = operation; }
    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public TicketRole getRole() { return role; }
    public void setRole(TicketRole role) { this.role = role; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    /** 链式构造，方便 Controller 一行组装。 */
    public TicketCommand op(TicketOperation v) { this.operation = v; return this; }
    public TicketCommand ticket(Long v) { this.ticketId = v; return this; }
    public TicketCommand req(String v) { this.requestId = v; return this; }
    public TicketCommand role(TicketRole v) { this.role = v; return this; }
    public TicketCommand operator(Long v) { this.operatorId = v; return this; }
    public TicketCommand title(String v) { this.title = v; return this; }
    public TicketCommand description(String v) { this.description = v; return this; }
    public TicketCommand location(String v) { this.location = v; return this; }
    public TicketCommand category(Long v) { this.categoryId = v; return this; }
    public TicketCommand priority(Integer v) { this.priority = v; return this; }
    public TicketCommand target(Long v) { this.targetId = v; return this; }
    public TicketCommand reason(String v) { this.reason = v; return this; }
    public TicketCommand content(String v) { this.content = v; return this; }

    /** 参数校验：把作业要求的参数校验落在统一入口。 */
    public void validate() {
        if (operation == null) {
            throw new IllegalArgumentException("operation 不能为空");
        }
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("requestId 不能为空（幂等必需）");
        }
        if (operation != TicketOperation.SUBMIT && ticketId == null) {
            throw new IllegalArgumentException("ticketId 不能为空");
        }
        if (operation != TicketOperation.AI_SUGGEST && role == null) {
            throw new IllegalArgumentException("role 不能为空（越权校验必需）");
        }
        if (operation != TicketOperation.SUBMIT
                && operation != TicketOperation.AI_SUGGEST
                && operatorId == null) {
            throw new IllegalArgumentException("operatorId 不能为空");
        }
        if (operation == TicketOperation.SUBMIT) {
            if (title == null || description == null || categoryId == null || location == null) {
                throw new IllegalArgumentException("提交工单必须提供 title/description/location/categoryId");
            }
        }
        if ((operation == TicketOperation.ASSIGN || operation == TicketOperation.ADOPT)
                && targetId == null && operation == TicketOperation.ASSIGN) {
            throw new IllegalArgumentException("派单必须提供 targetId");
        }
        if ((operation == TicketOperation.REJECT
                || operation == TicketOperation.ACCEPTANCE_REJECT
                || operation == TicketOperation.RECALL)
                && (reason == null || reason.trim().isEmpty())) {
            throw new IllegalArgumentException("驳回/返工/回收必须提供原因");
        }
    }

    /** 前端按钮权限查询用的精简命令。 */
    public static TicketCommand query(Long ticketId, TicketRole role) {
        return new TicketCommand().ticket(ticketId).role(role);
    }

    public static boolean isWrite(TicketOperation op) {
        return op != null && !List.of().contains(op);
    }
}
