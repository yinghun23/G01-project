import request from '@/utils/request'

// 工单分页多条件列表（三角色均可，返回全部工单的简略信息）
export const getTickets = (params) => request.get('/tickets', { params })

// 我的工单：提交人看本人提交，工程师看派给自己的（仅 REPORTER / ENGINEER，用于「我的工单 / 我的任务」页）
export const getMyTickets = (params) => request.get('/tickets/mine', { params })

// 联表详情（归属人完整；非归属人返回简略信息 fullDetail=false）
export const getTicketDetail = (id) => request.get(`/tickets/${id}`)

export const getStatusLogs = (id) => request.get(`/tickets/${id}/status-logs`)

export const getRecords = (id) => request.get(`/tickets/${id}/records`)

// 最新建议与候选评分（仅 DISPATCHER）
export const getSuggestionDetail = (id, config = {}) => request.get(`/tickets/${id}/suggestion`, config)

// 当前状态 + 当前角色下后端允许的操作（TicketOperation 枚举数组），用于渲染操作按钮
export const getTicketActions = (id, config = {}) => request.get(`/tickets/${id}/actions`, config)

// 建议预览：只计算不落库（REPORTER / DISPATCHER）
export const previewSuggestion = (data) => request.post('/ai/suggest', data)