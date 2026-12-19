import request from '@/utils/request'

// 账号审核：仅调度员可访问
export const getPendingUsers = () => request.get('/users/pending')
export const approveUser = (id, data = {}) => request.post(`/users/${id}/approve`, data)
export const rejectUser = (id, reason) => request.post(`/users/${id}/reject`, { reason })
export const getAuditLogs = () => request.get('/users/audit-logs')
