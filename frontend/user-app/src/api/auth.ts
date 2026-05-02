import { request } from './http'
import type { AuthorizeUrlResponse, SmsSendResponse, TokenResponse } from '@/types/api'

export function sendSmsCode(mobile: string, bizType = 'login') {
  return request<SmsSendResponse>('/api/auth/v1/sms/send-code', {
    method: 'POST',
    auth: false,
    data: { mobile, bizType },
  })
}

export function loginByMobile(mobile: string, code: string) {
  return request<TokenResponse>('/api/auth/v1/login/mobile', {
    method: 'POST',
    auth: false,
    data: { mobile, code },
  })
}

export function loginByPassword(mobile: string, password: string) {
  return request<TokenResponse>('/api/auth/v1/login/password', {
    method: 'POST',
    auth: false,
    data: { mobile, password },
  })
}

export function registerByMobile(mobile: string, code: string, password: string) {
  return request<TokenResponse>('/api/auth/v1/register', {
    method: 'POST',
    auth: false,
    data: { mobile, code, password },
  })
}

export function resetPassword(mobile: string, code: string, newPassword: string) {
  return request<void>('/api/auth/v1/forget-password', {
    method: 'POST',
    auth: false,
    data: { mobile, code, newPassword },
  })
}

export function changePassword(mobile: string, code: string, newPassword: string, oldPassword?: string) {
  return request<void>('/api/auth/v1/password/change', {
    method: 'POST',
    data: { mobile, code, oldPassword, newPassword },
  })
}

export function getWechatH5AuthorizeUrl(redirectUri: string) {
  return request<AuthorizeUrlResponse>(`/api/auth/v1/wechat/h5/authorize-url?redirectUri=${encodeURIComponent(redirectUri)}`, {
    auth: false,
  })
}

export function wechatH5Callback(code: string) {
  return request<TokenResponse>(`/api/auth/v1/wechat/h5/callback?code=${encodeURIComponent(code)}`, {
    auth: false,
  })
}
