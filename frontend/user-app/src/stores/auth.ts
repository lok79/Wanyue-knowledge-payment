import { defineStore } from 'pinia'
import { ApiError } from '@/api/http'
import { getProfile } from '@/api/user'
import { ACCESS_TOKEN_KEY, LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY, PROFILE_KEY, REFRESH_TOKEN_KEY } from '@/constants/storage'
import type { Profile, TokenResponse } from '@/types/api'

interface AuthState {
  accessToken: string
  refreshToken: string
  profile: Profile | null
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    accessToken: uni.getStorageSync(ACCESS_TOKEN_KEY) || '',
    refreshToken: uni.getStorageSync(REFRESH_TOKEN_KEY) || '',
    profile: readProfileCache(),
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.accessToken && uni.getStorageSync(ACCESS_TOKEN_KEY) === state.accessToken),
  },
  actions: {
    setTokens(tokens: TokenResponse) {
      this.accessToken = tokens.accessToken
      this.refreshToken = tokens.refreshToken
      uni.setStorageSync(ACCESS_TOKEN_KEY, tokens.accessToken)
      uni.setStorageSync(REFRESH_TOKEN_KEY, tokens.refreshToken)
    },
    async refreshProfile() {
      if (!this.accessToken) {
        this.profile = null
        return null
      }
      try {
        const profile = await getProfile()
        this.profile = profile
        uni.setStorageSync(PROFILE_KEY, JSON.stringify(profile))
        return profile
      } catch (error) {
        if (error instanceof ApiError && error.code === 'B0101') {
          this.clearSession()
        }
        throw error
      }
    },
    applyProfile(profile: Profile) {
      this.profile = profile
      uni.setStorageSync(PROFILE_KEY, JSON.stringify(profile))
    },
    clearSession() {
      this.accessToken = ''
      this.refreshToken = ''
      this.profile = null
      uni.removeStorageSync(ACCESS_TOKEN_KEY)
      uni.removeStorageSync(REFRESH_TOKEN_KEY)
      uni.removeStorageSync(PROFILE_KEY)
      uni.removeStorageSync(LAST_LOGIN_METHOD_KEY)
      uni.removeStorageSync(LAST_LOGIN_AT_KEY)
    },
  },
})

function readProfileCache() {
  const value = uni.getStorageSync(PROFILE_KEY)
  if (!value) {
    return null
  }
  try {
    return JSON.parse(value) as Profile
  } catch {
    return null
  }
}
