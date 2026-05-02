import { defineStore } from 'pinia'
import { createTeacherApi } from '../api/teacher'
import { useAuthStore } from './auth'
import { useRuntimeStore } from './runtime'

function money(value) {
  return Number(value || 0) > 0 ? `¥ ${(Number(value) / 100).toFixed(2)}` : '¥ 0.00'
}

export const useWorkspaceStore = defineStore('teacher-workspace', {
  state: () => ({
    notice: { type: 'info', text: '请先登录教师后台' },
    categories: [],
    courses: [],
    currentCourse: null,
    students: [],
    studentsTotal: 0,
    reportsSelf: [],
    reportsCourse: [],
    income: null,
    profile: null,
  }),
  getters: {
    dashboardCards(state) {
      return [
        { label: '课程数', value: state.courses.length, tone: 'gold' },
        { label: '学员记录', value: state.studentsTotal, tone: 'cyan' },
        { label: '累计收益', value: money(state.income?.totalRevenueCent), tone: 'green' },
        { label: '付费订单', value: state.income?.paidOrderCount ?? '-', tone: 'blue' },
      ]
    },
  },
  actions: {
    api() {
      return createTeacherApi(useRuntimeStore(), useAuthStore())
    },
    resetWorkspace(notice = { type: 'info', text: '请先登录教师后台' }) {
      this.notice = notice
      this.categories = []
      this.courses = []
      this.currentCourse = null
      this.students = []
      this.studentsTotal = 0
      this.reportsSelf = []
      this.reportsCourse = []
      this.income = null
      this.profile = null
    },
    setNotice(type, text) {
      this.notice = { type, text }
    },
    money,
    async ensureBaseContext() {
      const access = await this.api().accessCheck()
      if (!access.allowed) {
        throw new Error(access.message || '教师端访问未通过')
      }
      if (!this.categories.length) {
        const home = await this.api().getHome()
        this.categories = home.categories || []
      }
      return access
    },
    async bootstrap() {
      const access = await this.ensureBaseContext()
      await Promise.all([
        this.loadCourses(false),
        this.loadStudents('', false),
        this.loadReports('SELF', false),
        this.loadReports('COURSE', false),
        this.loadIncome(false),
        this.loadProfile(false),
      ])
      this.setNotice('success', '教师工作台已初始化。')
      return access
    },
    async loadCourses(notify = true) {
      await this.ensureBaseContext()
      const pageSize = 20
      const firstPage = await this.api().getCourses({ page: 1, pageSize })
      const total = Number(firstPage.total || 0)
      const totalPages = Math.max(1, Math.ceil(total / pageSize))
      const courseList = [...(firstPage.list || [])]
      for (let page = 2; page <= totalPages; page += 1) {
        const pageResult = await this.api().getCourses({ page, pageSize })
        courseList.push(...(pageResult.list || []))
      }
      const result = { ...firstPage, list: courseList }
      this.courses = courseList
      if (this.courses.length) {
        const currentId = this.courses.some((item) => item.id === this.currentCourse?.id)
          ? this.currentCourse.id
          : this.courses[0].id
        await this.selectCourse(currentId)
      } else {
        this.currentCourse = null
      }
      if (notify) this.setNotice('success', '课程列表已刷新。')
      return result
    },
    async selectCourse(id) {
      this.currentCourse = await this.api().getCourseDetail(id)
      return this.currentCourse
    },
    clearCurrentCourse() {
      this.currentCourse = null
    },
    async saveCourse(payload) {
      await this.ensureBaseContext()
      const result = this.currentCourse?.id
        ? await this.api().updateCourse(this.currentCourse.id, payload)
        : await this.api().createCourse(payload)
      await this.loadCourses(false)
      await this.selectCourse(result.id)
      this.setNotice('success', `课程已保存：${result.title}`)
      return result
    },
    async submitAudit() {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先保存课程。')
      }
      const result = await this.api().submitAudit(this.currentCourse.id)
      await this.loadCourses(false)
      this.setNotice('success', result.workflowStatus === 'RESHELF_PENDING' ? '新的课程版本已提交重新上架审核。' : '课程已提交审核。')
      return result
    },
    async submitOffShelf(reason) {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先选择课程。')
      }
      const result = await this.api().submitOffShelf(this.currentCourse.id, { reason })
      await this.loadCourses(false)
      await this.selectCourse(result.id)
      this.setNotice('success', '停售申请已提交，等待后台审核。')
      return result
    },
    async createLesson(payload) {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先保存课程。')
      }
      const result = await this.api().createLesson(this.currentCourse.id, payload)
      await this.selectCourse(this.currentCourse.id)
      this.setNotice('success', '课时已创建。')
      return result
    },
    async updateLesson(lessonId, payload) {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先保存课程。')
      }
      const result = await this.api().updateLesson(this.currentCourse.id, lessonId, payload)
      await this.selectCourse(this.currentCourse.id)
      this.setNotice('success', '课时已更新。')
      return result
    },
    async deleteLesson(lessonId) {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先保存课程。')
      }
      const result = await this.api().deleteLesson(this.currentCourse.id, lessonId)
      await this.selectCourse(this.currentCourse.id)
      this.setNotice('success', '课时已删除。')
      return result
    },
    async uploadLessonVideo(file, title = '') {
      await this.ensureBaseContext()
      if (!this.currentCourse?.id) {
        throw new Error('请先保存课程。')
      }
      const body = new FormData()
      body.append('file', file)
      if (title) body.append('title', title)
      const result = await this.api().uploadLessonVideo(this.currentCourse.id, body)
      this.setNotice('success', '视频已上传到阿里云 VOD。')
      return result
    },
    async loadStudents(keyword, notify = true) {
      await this.ensureBaseContext()
      const result = await this.api().getStudents(keyword)
      this.students = result.list || []
      this.studentsTotal = result.total || 0
      if (notify) this.setNotice('success', '学员列表已刷新。')
      return result
    },
    async loadReports(scope = 'SELF', notify = true) {
      await this.ensureBaseContext()
      const result = await this.api().getReports(scope)
      if (scope === 'COURSE') {
        this.reportsCourse = result.list || []
      } else {
        this.reportsSelf = result.list || []
      }
      if (notify) {
        this.setNotice('success', scope === 'COURSE' ? '课程投诉记录已刷新。' : '老师举报记录已刷新。')
      }
      return result
    },
    async appealReport(id, payload, scope = 'SELF') {
      await this.ensureBaseContext()
      const result = await this.api().appealReport(id, payload)
      if (scope === 'COURSE') {
        this.reportsCourse = this.reportsCourse.map((item) => (item.id === id ? result : item))
      } else {
        this.reportsSelf = this.reportsSelf.map((item) => (item.id === id ? result : item))
      }
      this.setNotice('success', '举报申诉已提交。')
      return result
    },
    async loadIncome(notify = true) {
      await this.ensureBaseContext()
      this.income = await this.api().getIncomeStats()
      if (notify) this.setNotice('success', '收益统计已刷新。')
      return this.income
    },
    async loadProfile(notify = true) {
      await this.ensureBaseContext()
      this.profile = await this.api().getProfile()
      if (notify) this.setNotice('success', '讲师资料已加载。')
      return this.profile
    },
    async saveProfile(payload) {
      await this.ensureBaseContext()
      this.profile = await this.api().updateProfile(payload)
      this.setNotice('success', '讲师资料已保存。')
      return this.profile
    },
  },
})
