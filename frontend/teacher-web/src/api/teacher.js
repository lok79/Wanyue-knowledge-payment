export function createTeacherApi(runtimeStore, authStore) {
  async function request(path, options = {}) {
    const headers = {}
    const isFormData = options.body instanceof FormData
    if (!isFormData) {
      headers['Content-Type'] = 'application/json'
    }
    if (options.auth !== false) {
      const token = authStore.accessToken.trim()
      if (!token) throw new Error('登录已失效，请重新登录。')
      headers.Authorization = `Bearer ${token}`
    }
    const response = await fetch(`${runtimeStore.baseUrl.trim()}${path}`, {
      method: options.method || 'GET',
      headers,
      body: options.body ? (isFormData ? options.body : JSON.stringify(options.body)) : undefined,
    })
    const payload = await response.json().catch(() => ({}))
    if (response.status === 401) {
      authStore.logout()
      const error = new Error(payload.message || '登录已失效，请重新登录。')
      error.code = payload.code || 'HTTP_401'
      error.payload = payload
      throw error
    }
    if (!response.ok || payload.code !== '0') {
      const error = new Error(payload.message || '请求失败')
      error.code = payload.code || `HTTP_${response.status || 0}`
      error.payload = payload
      throw error
    }
    return payload.data
  }

  return {
    accessCheck: () => request('/api/teacher/v1/access-check'),
    createOssPolicy: (body) => request('/api/file/v1/oss/policy', { method: 'POST', body }),
    getHome: () => request('/api/course/v1/home', { auth: false }),
    getCourses: ({ page = 1, pageSize = 20, keyword = '', status } = {}) => {
      const query = new URLSearchParams({
        page: String(page),
        pageSize: String(pageSize),
      })
      if (keyword) query.set('keyword', keyword)
      if (status !== undefined && status !== null && status !== '') {
        query.set('status', String(status))
      }
      return request(`/api/teacher/v1/course/mine?${query.toString()}`)
    },
    getCourseDetail: (id) => request(`/api/teacher/v1/course/${id}`),
    createCourse: (body) => request('/api/teacher/v1/course/create', { method: 'POST', body }),
    updateCourse: (id, body) => request(`/api/teacher/v1/course/${id}`, { method: 'PUT', body }),
    submitAudit: (id) => request(`/api/teacher/v1/course/${id}/submit-audit`, { method: 'POST' }),
    submitOffShelf: (id, body) => request(`/api/teacher/v1/course/${id}/submit-off-shelf`, { method: 'POST', body }),
    createLesson: (courseId, body) => request(`/api/teacher/v1/course/${courseId}/lesson/create`, { method: 'POST', body }),
    updateLesson: (courseId, lessonId, body) => request(`/api/teacher/v1/course/${courseId}/lesson/${lessonId}`, { method: 'PUT', body }),
    deleteLesson: (courseId, lessonId) => request(`/api/teacher/v1/course/${courseId}/lesson/${lessonId}`, { method: 'DELETE' }),
    uploadLessonVideo: (courseId, body) => request(`/api/teacher/v1/course/${courseId}/lesson/upload-video`, { method: 'POST', body }),
    getStudents(keyword) {
      const query = keyword ? `&keyword=${encodeURIComponent(keyword)}` : ''
      return request(`/api/teacher/v1/students?page=1&pageSize=50${query}`)
    },
    getLiveRooms(liveStatus) {
      const query = liveStatus !== '' && liveStatus !== undefined && liveStatus !== null
        ? `&liveStatus=${encodeURIComponent(String(liveStatus))}`
        : ''
      return request(`/api/teacher/v1/live/mine?page=1&pageSize=50${query}`)
    },
    getLiveChatMessages(roomId, beforeId = 0, limit = 50) {
      return request(`/api/live/v1/room/${roomId}/chat/messages?beforeId=${beforeId}&limit=${limit}`)
    },
    sendLiveChatMessage: (roomId, body) => request(`/api/live/v1/room/${roomId}/chat/messages`, { method: 'POST', body }),
    getLiveChatNotice: (roomId) => request(`/api/live/v1/room/${roomId}/chat/notice`),
    getLiveChatMutes: (roomId) => request(`/api/teacher/v1/live/${roomId}/chat/mutes`),
    deleteLiveChatMessage: (roomId, messageId) => request(`/api/teacher/v1/live/${roomId}/chat/messages/${messageId}`, { method: 'DELETE' }),
    muteLiveChatUser: (roomId, body) => request(`/api/teacher/v1/live/${roomId}/chat/mute`, { method: 'POST', body }),
    unmuteLiveChatUser: (roomId, body) => request(`/api/teacher/v1/live/${roomId}/chat/unmute`, { method: 'POST', body }),
    updateLiveChatNotice: (roomId, body) => request(`/api/teacher/v1/live/${roomId}/chat/notice`, { method: 'PUT', body }),
    createLive: (body) => request('/api/teacher/v1/live/create', { method: 'POST', body }),
    updateLive: (id, body) => request(`/api/teacher/v1/live/${id}`, { method: 'PUT', body }),
    cancelLive: (id) => request(`/api/teacher/v1/live/${id}`, { method: 'DELETE' }),
    startLive: (id) => request(`/api/teacher/v1/live/${id}/start`, { method: 'POST' }),
    stopLive: (id) => request(`/api/teacher/v1/live/${id}/stop`, { method: 'POST' }),
    getReports(scope = 'SELF') {
      return request(`/api/teacher/v1/reports?scope=${encodeURIComponent(scope)}&page=1&pageSize=50`)
    },
    appealReport: (id, body) => request(`/api/teacher/v1/reports/${id}/appeal`, { method: 'POST', body }),
    getIncomeStats: () => request('/api/teacher/v1/income/stats'),
    getProfile: () => request('/api/teacher/v1/profile'),
    updateProfile: (body) => request('/api/teacher/v1/profile', { method: 'PUT', body }),
  }
}
