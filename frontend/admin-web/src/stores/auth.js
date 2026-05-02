import { defineStore } from 'pinia'
import { createAuthApi } from '../api/auth'
import { useRuntimeStore } from './runtime'

const STORAGE_KEY = 'wanyue-admin-web-session'

function loadSession() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
  } catch {
    return {}
  }
}

export const useAuthStore = defineStore('admin-auth', {
  state: () => {
    const saved = loadSession()
    return {
      accessToken: saved.accessToken || '',
      refreshToken: saved.refreshToken || '',
      expireAt: saved.expireAt || 0,
      profile: saved.profile || null,
    }
  },
  getters: {
    isAuthenticated(state) {
      return Boolean(state.accessToken) && (!state.expireAt || Date.now() < state.expireAt)
    },
    displayName(state) {
      return state.profile?.nickname || state.profile?.mobile || '管理员'
    },
  },
  actions: {
    api() {
      return createAuthApi(useRuntimeStore())
    },
    persist() {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        accessToken: this.accessToken,
        refreshToken: this.refreshToken,
        expireAt: this.expireAt,
        profile: this.profile,
      }))
    },
    saveToken(data) {
      this.accessToken = data.accessToken
      this.refreshToken = data.refreshToken
      this.expireAt = Date.now() + Number(data.expireIn || 0) * 1000
      this.profile = null
      this.persist()
    },
    clearSession() {
      this.accessToken = ''
      this.refreshToken = ''
      this.expireAt = 0
      this.profile = null
      localStorage.removeItem(STORAGE_KEY)
    },
    async sendLoginCode(mobile) {
      return this.api().sendLoginCode(mobile)
    },
    async loginByPassword(payload) {
      const token = await this.api().loginByPassword(payload)
      this.saveToken(token)
      await this.loadProfile()
      this.assertAdmin()
      return this.profile
    },
    async loginByMobile(payload) {
      const token = await this.api().loginByMobile(payload)
      this.saveToken(token)
      await this.loadProfile()
      this.assertAdmin()
      return this.profile
    },
    async loadProfile() {
      if (!this.accessToken) {
        throw new Error('登录已失效，请重新登录。')
      }
      this.profile = await this.api().getProfile(this.accessToken)
      this.persist()
      return this.profile
    },
    assertAdmin() {
      if (this.profile?.roleType !== 'ADMIN') {
        const role = this.profile?.roleType || '未知角色'
        this.clearSession()
        throw new Error(`当前账号角色为 ${role}，不能进入运营后台。`)
      }
    },
    async ensureAdmin() {
      if (!this.isAuthenticated) {
        this.clearSession()
        return false
      }
      if (!this.profile) {
        await this.loadProfile()
      }
      this.assertAdmin()
      return true
    },
    logout() {
      const token = this.accessToken
      this.clearSession()
      if (token) {
        this.api().logout(token).catch(() => {})
      }
    },
  },
})
