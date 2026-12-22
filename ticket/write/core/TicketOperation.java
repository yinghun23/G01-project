package com.g01.ticket.modules.ticket.write.core;

/**
 * 工单写操作。对应 B 的 10 个写接口；存入 ticket_record.action / 状态日志备注。
 * 操作名与 C 的 schema 注释口径一致（SUBMIT/ASSIGN/ACCEPT/FINISH/VERIFY/REWORK/CLOSE）。
 */
public enum TicketOperation {

    SUBMIT,          // 提交工单（新建）
    AI_SUGGEST,      // 提交后生成 AI 建议（内部流转）
    ADOPT,           // 采纳 AI 建议 → 派单
    REJECT,          // 驳回 AI 建议 → 回退已提交（带原因）
    ASSIGN,          // 人工派单/改派
    ACCEPT,          // 工程师接单
    SUBMIT_RESULT,   // 提交处理结果 → FINISH
    APPEND_RECORD,   // 追加处理记录（状态不变）
    ACCEPTANCE_PASS, // 验收通过 → CLOSED
    ACCEPTANCE_REJECT,// 验收不通过 → 返工（状态回到 PROCESSING）
    RECALL,          // 回收订单 → 退回已提交，清空处理人（可重新派单）
    FORCE_CLOSE;     // 强制关闭 → CLOSED

    public String getCode() {
        return name();
    }
}
