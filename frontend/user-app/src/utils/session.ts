import { ACCESS_TOKEN_KEY, LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY, PROFILE_KEY, REFRESH_TOKEN_KEY } from '@/constants/storage'

export const SESSION_CLEARED_EVENT = 'auth:session-cleared'

let redirectingToLogin = false

export function clearStoredSession() {
  uni.removeStorageSync(ACCESS_TOKEN_KEY)
  uni.removeStorageSync(REFRESH_TOKEN_KEY)
  uni.removeStorageSync(PROFILE_KEY)
  uni.removeStorageSync(LAST_LOGIN_METHOD_KEY)
  uni.removeStorageSync(LAST_LOGIN_AT_KEY)
}

export function notifySessionCleared() {
  uni.$emit(SESSION_CLEARED_EVENT)
}

export function redirectToLogin(message = '请先登录') {
  if (redirectingToLogin) {
    return
  }
  redirectingToLogin = true
  uni.showToast({ title: message, icon: 'none' })
  setTimeout(() => {
    redirectingToLogin = false
    uni.reLaunch({ url: '/pages/login/index' })
  }, 120)
}

export function handleUnauthorized(message = '登录已过期，请重新登录') {
  clearStoredSession()
  notifySessionCleared()
  redirectToLogin(message)
}
