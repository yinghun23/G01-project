import request from '@/utils/request'

// 账号审核：仅调度员可访问
export const getPendingUsers = () => request.get('/users/pending')
export const approveUser = (id, data = {}) => request.post(`/users/${id}/approve`, data)
export const rejectUser = (id, reason) => request.post(`/users/${id}/reject`, { reason })
export const getAuditLogs = () => request.get('/users/audit-logs')

// 账号管理：仅调度员可访问
export const getUsers = (params) => request.get('/users', { params })
export const manageUser = (id, data) => request.put(`/users/${id}`, data)

// 本人修改密码（所有登录角色）
export const changePassword = (data) => request.post('/auth/password', data)

// 报表导出（仅调度员，返回 CSV Blob）
export const exportTicketsCsv = (params) => request.get('/exports/tickets', { params, responseType: 'blob' })
export const exportStatsCsv = (params) => request.get('/exports/stats', { params, responseType: 'blob' })

export function downloadCsv(blob, filename) {
  const url = URL.createObjectURL(new Blob([blob], { type: 'text/csv;charset=utf-8' }))
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
