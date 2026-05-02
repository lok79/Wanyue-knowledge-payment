export function createAuthApi(runtimeStore) {
  async function request(path, options = {}) {
    const headers = { 'Content-Type': 'application/json' }
    if (options.token) {
      headers.Authorization = `Bearer ${options.token}`
    }
    const response = await fetch(`${runtimeStore.baseUrl.trim()}${path}`, {
      method: options.method || 'GET',
      headers,
      body: options.body ? JSON.stringify(options.body) : undefined,
    })
    const payload = await response.json().catch(() => ({}))
    if (!response.ok || payload.code !== '0') {
      throw new Error(payload.message || '请求失败')
    }
    return payload.data
  }

  return {
    loginByPassword: (body) => request('/api/auth/v1/login/password', { method: 'POST', body }),
    loginByMobile: (body) => request('/api/auth/v1/login/mobile', { method: 'POST', body }),
    sendLoginCode: (mobile) => request('/api/auth/v1/sms/send-login-code', { method: 'POST', body: { mobile, bizType: 'login' } }),
    getProfile: (token) => request('/api/user/v1/profile', { token }),
    logout: (token) => request('/api/auth/v1/logout', { method: 'POST', token }),
  }
}
