import type { ApiEnvelope } from '@/types/api'
import { ACCESS_TOKEN_KEY } from '@/constants/storage'
import { handleUnauthorized } from '@/utils/session'
import { isLocalApiBaseUrl, joinApiUrl, resolveApiBaseUrl } from '@/utils/url'

const API_BASE = resolveApiBaseUrl()

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: unknown
  auth?: boolean
}

export class ApiError extends Error {
  code: string
  requestId?: string

  constructor(code: string, message: string, requestId?: string) {
    super(message)
    this.code = code
    this.requestId = requestId
  }
}

export function request<T>(url: string, options: RequestOptions = {}) {
  const requestUrl = joinApiUrl(API_BASE, url)
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
  }
  const accessToken = uni.getStorageSync(ACCESS_TOKEN_KEY)
  if (options.auth !== false && accessToken) {
    headers.Authorization = `Bearer ${accessToken}`
  }

  return new Promise<T>((resolve, reject) => {
    uni.request({
      url: requestUrl,
      method: options.method || 'GET',
      data: options.data as UniApp.RequestOptions['data'],
      header: headers,
      success: (response) => {
        const envelope = response.data as ApiEnvelope<T>
        if (response.statusCode === 401 || envelope?.code === 'A0001' || envelope?.code === 'A0002' || envelope?.code === 'A0003') {
          const message = envelope?.message || '登录已过期，请重新登录'
          handleUnauthorized(message)
          reject(new ApiError(envelope?.code || 'A0001', message))
          return
        }
        if (response.statusCode < 200 || response.statusCode >= 300 || envelope?.code !== '0') {
          reject(new ApiError(envelope?.code || 'S0001', envelope?.message || '请求失败', envelope?.requestId))
          return
        }
        resolve(envelope.data)
      },
      fail: (error) => {
        reject(new ApiError('S0001', formatRequestErrorMessage(requestUrl, error?.errMsg)))
      },
    })
  })
}

function formatRequestErrorMessage(requestUrl: string, errMsg?: string) {
  const normalized = (errMsg || '').trim()
  const lowerCaseMessage = normalized.toLowerCase()

  if (lowerCaseMessage.includes('url not in domain list')) {
    return '当前请求域名未被运行环境放行，请检查接口域名配置。'
  }

  if (lowerCaseMessage.includes('certificate') || lowerCaseMessage.includes('ssl')) {
    return '接口 HTTPS 证书校验失败，请改用受信任的 HTTPS 域名。'
  }

  if (isLocalApiBaseUrl(API_BASE)) {
    return `当前仍在请求本机地址 ${requestUrl}，请把 VITE_API_BASE_URL 改成可访问的服务地址后重新构建。`
  }

  if (normalized) {
    return `网络请求失败：${normalized}`
  }

  return '网络连接失败，请检查服务是否启动'
}
