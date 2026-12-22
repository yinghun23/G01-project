export const ROLE_LABEL = {
  REPORTER: '提交人',
  ENGINEER: '工程师',
  DISPATCHER: '调度员',
}

export const ROLE_HOME = {
  REPORTER: '/reporter/submit',
  ENGINEER: '/engineer/tickets',
  DISPATCHER: '/dispatcher/tickets',
}

// 与后端 TicketStatus 枚举、schema.sql 完全一致
export const STATUS_META = {
  SUBMITTED: { label: '已提交', color: '#64748b', bg: '#f1f5f9' },
  AI_SUGGESTED: { label: 'AI 建议', color: '#c2410c', bg: '#ffedd5' },
  ASSIGNED: { label: '已派单', color: '#1d4ed8', bg: '#dbeafe' },
  PROCESSING: { label: '处理中', color: '#6d28d9', bg: '#ede9fe' },
  CLOSED: { label: '已关闭', color: '#047857', bg: '#d1fae5' },
}

export const STATUS_OPTIONS = Object.entries(STATUS_META).map(([value, meta]) => ({
  value,
  label: meta.label,
}))

// 优先级：1 低 2 中 3 高
export const PRIORITY_META = {
  1: { label: '低', color: '#475569', bg: '#f1f5f9' },
  2: { label: '中', color: '#b45309', bg: '#fef3c7' },
  3: { label: '高', color: '#b91c1c', bg: '#fee2e2' },
}

export const PRIORITY_OPTIONS = Object.entries(PRIORITY_META).map(([value, meta]) => ({
  value: Number(value),
  label: meta.label,
}))

// 工程师能力等级（与 engineer.skill_level / AssessmentUpdateDTO 一致）
export const SKILL_LEVEL_META = {
  JUNIOR: { label: '初级', color: '#64748b', bg: '#f1f5f9' },
  MIDDLE: { label: '中级', color: '#1d4ed8', bg: '#dbeafe' },
  SENIOR: { label: '高级', color: '#b45309', bg: '#fef3c7' },
  EXPERT: { label: '专家', color: '#047857', bg: '#d1fae5' },
}

export const SKILL_LEVEL_OPTIONS = Object.entries(SKILL_LEVEL_META).map(([value, meta]) => ({
  value,
  label: meta.label,
}))

// 记录/日志动作的中文名，兼容 schema.sql 注释与 B 的 TicketOperation 两套命名
export const ACTION_LABEL = {
  SUBMIT: '提交工单',
  AI_SUGGEST: '生成 AI 建议',
  CONFIRM: '采纳建议',
  ADOPT: '采纳建议',
  REJECT: '驳回建议',
  ASSIGN: '人工派单',
  ACCEPT: '接单',
  FINISH: '提交处理结果',
  SUBMIT_RESULT: '提交处理结果',
  APPEND_RECORD: '追加处理记录',
  VERIFY: '验收通过',
  ACCEPTANCE_PASS: '验收通过',
  REWORK: '验收不通过',
  ACCEPTANCE_REJECT: '验收不通过',
  CLOSE: '关闭工单',
  FORCE_CLOSE: '强制关闭',
  RECALL: '回收订单',
  EDIT_TICKET: '修改工单信息',
}
