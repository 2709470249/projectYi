import { defineStore } from 'pinia'
import http from '../api/http'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('topic_token') || '',
    user: JSON.parse(localStorage.getItem('topic_user') || 'null')
  }),
  getters: {
    isAdmin: (state) => state.user?.role === 'ADMIN',
    displayName: (state) => state.user?.displayName || state.user?.username || ''
  },
  actions: {
    async login(form) {
      const data = await http.post('/auth/login', form)
      this.token = data.token
      this.user = data.user
      localStorage.setItem('topic_token', data.token)
      localStorage.setItem('topic_user', JSON.stringify(data.user))
      return data
    },
    async fetchMe() {
      const data = await http.get('/auth/me')
      this.user = data
      localStorage.setItem('topic_user', JSON.stringify(data))
      return data
    },
    async logout() {
      try {
        await http.post('/auth/logout')
      } catch (e) {
        // 忽略退出接口异常，本地清除即可
      }
      this.clear()
    },
    clear() {
      this.token = ''
      this.user = null
      localStorage.removeItem('topic_token')
      localStorage.removeItem('topic_user')
    }
  }
})
