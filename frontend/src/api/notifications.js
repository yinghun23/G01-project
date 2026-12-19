import request from '@/utils/request'

export const getNotifications = () => request.get('/notifications')
export const getUnreadCount = () => request.get('/notifications/unread-count')
export const markRead = (id) => request.put(`/notifications/${id}/read`)
export const markAllRead = () => request.put('/notifications/read-all')
