import { defineStore } from 'pinia'
import { login as loginApi, getMe, logout as logoutApi } from '@/api/auth'

const TOKEN_KEY = 'g01_token'
const USER_KEY = 'g01_user'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: JSON.parse(localStorage.getItem(USER_KEY) || 'null'),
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
      localStorage.setItem(TOKEN_KEY, data.token)
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      return data
    },
    async fetchMe() {
      this.user = await getMe()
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
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})