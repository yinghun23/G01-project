import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
})

request.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

/**
 * 后端统一响应 Result：{ code, message, data, timestamp }
 * - 成功：HTTP 200 + code=200，直接返回 data
 * - 业务规则失败（非法流转、乐观锁冲突等）：HTTP 200 + code=1000
 * - 参数/认证/权限/不存在：HTTP 400/401/403/404，响应体仍是 Result
 * 调用方可在 config 上传 silentError: true 关闭自动错误提示（自行兜底）。
 */
request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) return body.data
      const message = body.message || '操作失败'
      if (!response.config?.silentError) ElMessage.error(message)
      return Promise.reject(Object.assign(new Error(message), { code: body.code }))
    }
    return body
  },
  async (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const message =
      body?.message || (status ? `请求失败（HTTP ${status}）` : '网络异常，请确认后端服务已启动')

    if (status === 401) {
      useAuthStore().clear()
      ElMessage.warning(message || '登录已过期，请重新登录')
      try {
        const { default: router } = await import('@/router')
        const current = router.currentRoute.value
        if (current.path !== '/login') {
          router.replace({ path: '/login', query: { redirect: current.fullPath } })
        }
      } catch (e) {
        window.location.href = '/login'
      }
    } else if (!error.config?.silentError) {
      ElMessage.error(message)
    }
    return Promise.reject(Object.assign(error, { code: body?.code ?? status, message }))
  }
)

export default request