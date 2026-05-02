import { defineStore } from 'pinia'
import { createAdminApi } from '../api/admin'
import { useAuthStore } from './auth'
import { useRuntimeStore } from './runtime'

function money(value) {
  return Number(value || 0) > 0 ? `¥ ${(Number(value) / 100).toFixed(2)}` : '¥ 0.00'
}

export const useWorkspaceStore = defineStore('admin-workspace', {
  state: () => ({
    notice: { type: 'info', text: '' },
    dashboard: null,
    users: [],
    courses: [],
    teacherAuths: [],
    orders: [],
    reports: [],
    news: [],
    homeBannerList: [],
    configList: [],
  }),
  getters: {
    dashboardCards(state) {
      if (!state.dashboard) return []
      return [
        { label: '用户总数', value: state.dashboard.userCount, tone: 'teal' },
        { label: '讲师总数', value: state.dashboard.teacherCount, tone: 'blue' },
        { label: '课程总数', value: state.dashboard.courseCount, tone: 'cyan' },
        { label: '待审课程申请', value: state.dashboard.pendingCourseCount, tone: 'orange' },
        { label: '待审认证', value: state.dashboard.pendingTeacherAuthCount, tone: 'yellow' },
        { label: '已支付订单', value: state.dashboard.paidOrderCount, tone: 'green' },
        { label: '累计收入', value: money(state.dashboard.revenueCent), tone: 'violet' },
        { label: '今日收入', value: money(state.dashboard.todayRevenueCent), tone: 'red' },
      ]
    },
  },
  actions: {
    api() {
      return createAdminApi(useRuntimeStore(), useAuthStore())
    },
    setNotice(type, text) {
      this.notice = { type, text }
    },
    money,
    async bootstrap() {
      await Promise.all([
        this.loadDashboard(false),
        this.loadUsers({ keyword: '', roleType: '', status: '' }, false),
        this.loadCourses(false),
        this.loadTeacherAuth(false),
        this.loadOrders({ keyword: '', orderStatus: '', refundAuditStatus: 1 }, false),
        this.loadReports({ keyword: '', reportType: '', status: '' }, false),
        this.loadNews(false),
        this.loadConfig(false),
      ])
      this.setNotice('success', '后台数据已初始化。')
    },
    async loadDashboard(notify = true) {
      this.dashboard = await this.api().getDashboard()
      if (notify) this.setNotice('success', '数据看板已刷新。')
      return this.dashboard
    },
    async loadUsers(filters, notify = true) {
      const data = await this.api().getUsers(filters)
      this.users = data.list || []
      if (notify) this.setNotice('success', `用户列表已刷新，共 ${data.total} 条。`)
      return data
    },
    async banUser(user, banned, reason) {
      const data = await this.api().banUser(user.id, { banned, reason })
      this.setNotice('success', `用户已${banned ? '封禁' : '解封'}。`)
      return data
    },
    async loadCourses(notify = true) {
      const data = await this.api().getCourseReviews()
      this.courses = data.list || []
      if (notify) this.setNotice('success', '课程审核列表已刷新。')
      return data
    },
    async loadPendingCourseDetail(id) {
      return this.api().getPendingCourseDetail(id)
    },
    async auditCourse(id, action, remark) {
      const data = await this.api().auditCourse(id, { action, remark })
      if (action === 'PASS' && data.saleStatus === 2) {
        this.setNotice('success', '停售申请已通过，课程已进入停售编辑中。')
      } else if (action === 'REJECT' && data.offShelfStatus === 2) {
        this.setNotice('success', '停售申请已驳回。')
      } else if (action === 'REJECT' && data.draftStatus === -1) {
        this.setNotice('success', '重新上架申请已驳回。')
      } else {
        this.setNotice('success', `课程已${action === 'PASS' ? '审核通过' : '驳回'}。`)
      }
      return data
    },
    async loadTeacherAuth(notify = true) {
      const data = await this.api().getPendingTeacherAuth()
      this.teacherAuths = data.list || []
      if (notify) this.setNotice('success', '讲师认证列表已刷新。')
      return data
    },
    async auditTeacherAuth(id, action, remark) {
      const data = await this.api().auditTeacherAuth(id, { action, remark })
      this.setNotice('success', `讲师认证已${action === 'PASS' ? '通过' : '驳回'}。`)
      return data
    },
    async loadOrders(filters, notify = true) {
      const data = await this.api().getOrders(filters)
      this.orders = data.list || []
      if (notify) this.setNotice('success', '订单列表已刷新。')
      return data
    },
    async loadReports(filters, notify = true) {
      const data = await this.api().getReports(filters)
      this.reports = data.list || []
      if (notify) this.setNotice('success', '投诉举报列表已刷新。')
      return data
    },
    async loadReportDetail(id) {
      return this.api().getReportDetail(id)
    },
    async processReport(id, status, adminRemark) {
      const data = await this.api().processReport(id, { status, adminRemark })
      this.setNotice('success', status === 1 ? '举报记录已标记为处理中。' : '举报记录已处理完成。')
      return data
    },
    async auditRefundApply(id, action, remark) {
      const data = await this.api().auditRefundApply(id, { action, remark })
      this.setNotice('success', `退款申请已${action === 'PASS' ? '通过并执行退款' : '驳回'}。`)
      return data
    },
    async reconcileRefundApply(id) {
      const data = await this.api().reconcileRefundApply(id)
      this.setNotice('success', '退款状态已同步。')
      return data
    },
    async loadNews(notify = true) {
      const data = await this.api().getNews()
      this.news = data.list || []
      if (notify) this.setNotice('success', '内容列表已刷新。')
      return data
    },
    async loadHomeBanners(notify = true) {
      const data = await this.api().getHomeBanners()
      this.homeBannerList = (data.list || []).map((item, index) => ({
        id: item.id || `banner-${Date.now()}-${index}`,
        imageUrl: item.imageUrl || '',
        theme: item.theme || 'gold',
        eyebrow: item.eyebrow || '',
        title: item.title || '',
        subtitle: item.subtitle || '',
        chip: item.chip || '',
        corner: item.corner || '',
        linkType: item.linkType || 'COURSE_LIST',
        linkValue: item.linkValue || '',
        sort: Number.isFinite(item.sort) ? item.sort : index,
        enabled: item.enabled !== false,
      }))
      if (notify) this.setNotice('success', '首页轮播已刷新。')
      return data
    },
    addHomeBanner() {
      this.homeBannerList.push({
        id: `banner-${Date.now()}-${Math.random().toString(16).slice(2, 8)}`,
        imageUrl: '',
        theme: 'gold',
        eyebrow: '',
        title: '',
        subtitle: '',
        chip: '',
        corner: '',
        linkType: 'COURSE_LIST',
        linkValue: '',
        sort: this.homeBannerList.length,
        enabled: true,
      })
    },
    removeHomeBanner(index) {
      this.homeBannerList.splice(index, 1)
    },
    async saveHomeBanners() {
      const items = this.homeBannerList
        .map((item, index) => ({
          id: String(item.id || '').trim(),
          imageUrl: String(item.imageUrl || '').trim(),
          theme: String(item.theme || 'gold').trim() || 'gold',
          eyebrow: String(item.eyebrow || '').trim(),
          title: String(item.title || '').trim(),
          subtitle: String(item.subtitle || '').trim(),
          chip: String(item.chip || '').trim(),
          corner: String(item.corner || '').trim(),
          linkType: String(item.linkType || 'COURSE_LIST').trim() || 'COURSE_LIST',
          linkValue: String(item.linkValue || '').trim(),
          sort: Number(item.sort || 0),
          enabled: item.enabled !== false,
        }))
        .filter((item) => item.imageUrl || item.title || item.subtitle || item.chip || item.corner)
      items.forEach((item, index) => {
        if (!item.imageUrl) throw new Error(`第 ${index + 1} 张轮播图缺少图片地址。`)
        if (!item.title) throw new Error(`第 ${index + 1} 张轮播图缺少主标题。`)
        if (item.linkType === 'CUSTOM_PATH' && !item.linkValue) {
          throw new Error(`第 ${index + 1} 张轮播图选择了自定义页面，但还没有填写页面路径。`)
        }
      })
      const data = await this.api().updateHomeBanners({ items })
      this.homeBannerList = (data.list || []).map((item, index) => ({
        id: item.id || `banner-${Date.now()}-${index}`,
        imageUrl: item.imageUrl || '',
        theme: item.theme || 'gold',
        eyebrow: item.eyebrow || '',
        title: item.title || '',
        subtitle: item.subtitle || '',
        chip: item.chip || '',
        corner: item.corner || '',
        linkType: item.linkType || 'COURSE_LIST',
        linkValue: item.linkValue || '',
        sort: Number.isFinite(item.sort) ? item.sort : index,
        enabled: item.enabled !== false,
      }))
      this.setNotice('success', '首页轮播已保存。')
      return data
    },
    async loadConfig(notify = true) {
      const data = await this.api().getConfig()
      this.configList = (data.list || []).map((item) => ({ ...item }))
      if (notify) this.setNotice('success', '系统配置已加载。')
      return data
    },
    addConfigRow() {
      this.configList.push({ configKey: '', configValue: '', remark: '' })
    },
    async saveConfig() {
      const items = this.configList
        .map((item) => ({
          configKey: String(item.configKey || '').trim(),
          configValue: String(item.configValue || '').trim(),
          remark: String(item.remark || '').trim(),
        }))
        .filter((item) => item.configKey && item.configValue)
      if (!items.length) {
        throw new Error('至少保留一项有效配置。')
      }
      const data = await this.api().updateConfig({ items })
      this.configList = (data.list || []).map((item) => ({ ...item }))
      this.setNotice('success', '系统配置已保存。')
      return data
    },
  },
})
