/**
 * 工单写接口的唯一出口 —— 严格对齐 main（合并 B 工单写流程之后的真实契约）。
 *
 * 后端：com.g01.ticket.modules.ticket.write.controller.TicketWriteController
 * 约定：
 *  - 所有请求体都必须带 requestId（幂等键，同一次操作重试不要更换）
 *  - 身份来自 JWT（Authorization: Bearer <token>），不再使用 X-User-Id
 *  - 写接口统一返回 Result<Void>（data 为 null），前端操作成功后重新拉取详情
 *  - adopt / assign 的 engineerId 均传「系统账号 id（engineer.user_id / sys_user.id）」，
 *    也就是候选 VO 里的 userId，而不是工程师档案 id（engineer.id）
 */
import request from '@/utils/request'

export const newRequestId = () => {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

// 提交工单并同步生成 AI 建议（仅 REPORTER；SUBMITTED → AI_SUGGESTED）
// body: { requestId, title, description, location, categoryId, priority }
export const submitTicket = (data) => request.post('/tickets/submit', data)

// 采纳 AI 建议（DISPATCHER，AI_SUGGESTED → ASSIGNED）
// engineerId 传建议工程师的 userId（由候选 engineerId → userId 映射得到）
export const adoptSuggestion = (id, engineerUserId, requestId) =>
  request.post(`/tickets/${id}/adopt`, { requestId, engineerId: engineerUserId })

// 驳回 AI 建议（DISPATCHER，AI_SUGGESTED → SUBMITTED，reason 必填 ≤255）
export const rejectSuggestion = (id, reason, requestId) =>
  request.post(`/tickets/${id}/reject`, { requestId, reason })

// 人工派单 / 改派（DISPATCHER，SUBMITTED / AI_SUGGESTED → ASSIGNED）
// engineerId 传被派工程师的 userId；reason 选填
export const assignTicket = (id, engineerUserId, requestId, reason) =>
  request.post(`/tickets/${id}/assign`, { requestId, engineerId: engineerUserId, reason })

// 接单（ENGINEER，ASSIGNED → PROCESSING）
export const acceptTicket = (id, requestId) =>
  request.post(`/tickets/${id}/accept`, { requestId })

// 提交处理结果（ENGINEER，PROCESSING 自环，写 ticket_record 与 finish_time）
export const submitResult = (id, content, requestId) =>
  request.post(`/tickets/${id}/finish`, { requestId, content })

// 追加处理记录（ENGINEER，PROCESSING 自环，只写 ticket_record）
export const appendRecord = (id, content, requestId) =>
  request.post(`/tickets/${id}/records`, { requestId, content })

// 验收通过（REPORTER / DISPATCHER，PROCESSING → CLOSED）
// score 可选 1-5：提交人给工程师打分，后端重算 engineer.avg_score 供 AI 候选打分使用
export const acceptancePass = (id, requestId, score) =>
  request.post(`/tickets/${id}/verify`, { requestId, score })

// 验收不通过 / 返工（REPORTER / DISPATCHER，PROCESSING 自环，rework_count + 1，reason 必填）
export const acceptanceReject = (id, reason, requestId) =>
  request.post(`/tickets/${id}/rework`, { requestId, reason })

// 回收订单（DISPATCHER，ASSIGNED / PROCESSING → SUBMITTED，清空处理人，reason 必填）
// 后端写 ticket_status_log 与 ticket_record（action=RECALL），回收后可重新派单
export const recallTicket = (id, reason, requestId) =>
  request.post(`/tickets/${id}/recall`, { requestId, reason })

// 强制关闭（DISPATCHER，任意非终态 → CLOSED，reason 必填）
export const forceClose = (id, reason, requestId) =>
  request.post(`/tickets/${id}/close`, { requestId, reason })

// 调度员编辑工单基础信息：title / description / location / categoryId / priority / version
export const updateTicketInfo = (id, data) => request.put(`/tickets/${id}`, data)
