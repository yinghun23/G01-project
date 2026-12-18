import request from '@/utils/request'

// 全部仅调度员可访问
export const getOverview = () => request.get('/stats/overview')

export const getAdoption = (params) => request.get('/stats/adoption', { params })

export const getDuration = () => request.get('/stats/duration')