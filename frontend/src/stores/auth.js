import { defineStore } from 'pinia'
import { login as loginApi, getMe, logout as logoutApi } from '@/api/auth'

const TOKEN_KEY = 'g01_token'
const USER_KEY = 'g01_user'

// 同一浏览器同时登录多个角色时，localStorage 会在窗口之间共享，刷新后会被最后一个窗口的账号覆盖。
// 认证身份只读每个窗口独立的 sessionStorage；localStorage 仅保留一份镜像给 Console 调试脚本读取。
// 升级后请刷新三个窗口并分别重新登录一次，让每窗口建立自己的 sessionStorage。
const getStored = (key) => sessionStorage.getItem(key)

function getStoredUser() {
  try {
    return JSON.parse(getStored(USER_KEY) || 'null')
  } catch (e) {
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: getStored(TOKEN_KEY) || '',
    user: getStoredUser(),
  }),
  getters: {
    isLogin: (state) => !!state.token,
    role: (state) => state.user?.role || '',
  },
  actions: {
    async login(form) {
      // LoginVO: { token, tokenType, expiresIn, user: UserInfoVO }
      const data = await loginApi(form)
      this.token = data.token
      this.user = data.user
      sessionStorage.setItem(TOKEN_KEY, data.token)
      sessionStorage.setItem(USER_KEY, JSON.stringify(data.user))
      localStorage.setItem(TOKEN_KEY, data.token)
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      return data
    },
    async fetchMe() {
      this.user = await getMe()
      sessionStorage.setItem(USER_KEY, JSON.stringify(this.user))
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
      return this.user
    },
    async logout() {
      try {
        await logoutApi()
      } catch (e) {
        /* 登出接口异常不阻塞本地清理 */
      }
      this.clear()
    },
    clear() {
      this.token = ''
      this.user = null
      sessionStorage.removeItem(TOKEN_KEY)
      sessionStorage.removeItem(USER_KEY)
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})
