import request from '@/utils/request'

// 工单分类（登录用户可读，增删改仅调度员）
export const getCategories = (params) => request.get('/categories', { params })
export const getCategoryDetail = (id) => request.get(`/categories/${id}`)
export const createCategory = (data) => request.post('/categories', data)
export const updateCategory = (id, data) => request.put(`/categories/${id}`, data)
export const deleteCategory = (id) => request.delete(`/categories/${id}`)

// 工程师档案
export const getEngineers = (params) => request.get('/engineers', { params })
export const getEngineerDetail = (id) => request.get(`/engineers/${id}`)
export const updateDuty = (id, onDuty) => request.put(`/engineers/${id}/duty`, null, { params: { onDuty } })
export const updateCapacity = (id, capacity) => request.put(`/engineers/${id}/capacity`, { capacity })

// 能力评估：工程师只读自己的档案，调度员可查看与调整
export const getMyProfile = () => request.get('/engineers/me')
export const getAssessments = (id) => request.get(`/engineers/${id}/assessments`)
export const updateAssessment = (id, data) => request.put(`/engineers/${id}/assessment`, data)