import request from '@/utils/request'

// 工单附件：上传走 multipart，下载返回 blob（经 JWT 校验 + 工单归属校验）
export const getAttachments = (ticketId) => request.get(`/tickets/${ticketId}/attachments`)

export const uploadAttachment = (ticketId, file) => {
  const fd = new FormData()
  fd.append('file', file)
  return request.post(`/tickets/${ticketId}/attachments`, fd)
}

export const getAttachmentBlob = (ticketId, aid) =>
  request.get(`/tickets/${ticketId}/attachments/${aid}`, { responseType: 'blob' })

export const deleteAttachment = (ticketId, aid) =>
  request.delete(`/tickets/${ticketId}/attachments/${aid}`)
