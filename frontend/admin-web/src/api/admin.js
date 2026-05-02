export function createAdminApi(runtimeStore, authStore) {
  async function request(path, options = {}) {
    const token = authStore.accessToken.trim()
    if (!token) {
      throw new Error('登录已失效，请重新登录。')
    }
    const response = await fetch(`${runtimeStore.baseUrl.trim()}${path}`, {
      method: options.method || 'GET',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: options.body ? JSON.stringify(options.body) : undefined,
    })
    const payload = await response.json().catch(() => ({}))
    if (response.status === 401) {
      authStore.logout()
      throw new Error(payload.message || '登录已失效，请重新登录。')
    }
    if (!response.ok || payload.code !== '0') {
      throw new Error(payload.message || '请求失败')
    }
    return payload.data
  }

  return {
    getDashboard: () => request('/api/admin/v1/dashboard/overview'),
    createOssPolicy: (body) => request('/api/file/v1/oss/policy', { method: 'POST', body }),
    getUsers({ keyword, roleType, status }) {
      const params = new URLSearchParams({ page: '1', pageSize: '50' })
      if (keyword) params.set('keyword', keyword)
      if (roleType) params.set('roleType', roleType)
      if (status !== '' && status !== undefined && status !== null) params.set('status', String(status))
      return request(`/api/admin/v1/users?${params.toString()}`)
    },
    banUser: (id, body) => request(`/api/admin/v1/users/${id}/ban`, { method: 'POST', body }),
    getCourseReviews: () => request('/api/admin/v1/courses/review-list?page=1&pageSize=100'),
    getPendingCourseDetail: (id) => request(`/api/admin/v1/courses/${id}`),
    auditCourse: (id, body) => request(`/api/admin/v1/courses/${id}/audit`, { method: 'POST', body }),
    getPendingTeacherAuth: () => request('/api/admin/v1/teacher-auth/pending?page=1&pageSize=50'),
    auditTeacherAuth: (id, body) => request(`/api/admin/v1/teacher-auth/${id}/audit`, { method: 'POST', body }),
    getOrders({ keyword, orderStatus, refundAuditStatus }) {
      const params = new URLSearchParams({ page: '1', pageSize: '50' })
      if (keyword) params.set('keyword', keyword)
      if (orderStatus !== '' && orderStatus !== undefined && orderStatus !== null) params.set('orderStatus', String(orderStatus))
      if (refundAuditStatus !== '' && refundAuditStatus !== undefined && refundAuditStatus !== null) {
        params.set('refundAuditStatus', String(refundAuditStatus))
      }
      return request(`/api/admin/v1/orders?${params.toString()}`)
    },
    getLiveRooms({ liveStatus, accessType }) {
      const params = new URLSearchParams({ page: '1', pageSize: '50' })
      if (liveStatus !== '' && liveStatus !== undefined && liveStatus !== null) params.set('liveStatus', String(liveStatus))
      if (accessType) params.set('accessType', accessType)
      return request(`/api/admin/v1/live/rooms?${params.toString()}`)
    },
    getReports({ keyword, reportType, status }) {
      const params = new URLSearchParams({ page: '1', pageSize: '50' })
      if (keyword) params.set('keyword', keyword)
      if (reportType) params.set('reportType', reportType)
      if (status !== '' && status !== undefined && status !== null) params.set('status', String(status))
      return request(`/api/admin/v1/reports?${params.toString()}`)
    },
    getReportDetail: (id) => request(`/api/admin/v1/reports/${id}`),
    processReport: (id, body) => request(`/api/admin/v1/reports/${id}/process`, { method: 'POST', body }),
    auditRefundApply: (id, body) => request(`/api/admin/v1/refund-applies/${id}/audit`, { method: 'POST', body }),
    reconcileRefundApply: (id) => request(`/api/admin/v1/refund-applies/${id}/reconcile`, { method: 'POST' }),
    getNews: () => request('/api/admin/v1/news/list?page=1&pageSize=50'),
    getHomeBanners: () => request('/api/admin/v1/home/banners'),
    updateHomeBanners: (body) => request('/api/admin/v1/home/banners', { method: 'PUT', body }),
    getConfig: () => request('/api/admin/v1/system/config'),
    updateConfig: (body) => request('/api/admin/v1/system/config', { method: 'PUT', body }),
  }
}
