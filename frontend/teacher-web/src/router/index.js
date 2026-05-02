import { createRouter, createWebHistory } from 'vue-router'
import TeacherLayout from '../layouts/TeacherLayout.vue'
import { useAuthStore } from '../stores/auth'

const routes = [
  {
    path: '/login',
    name: 'teacher-login',
    component: () => import('../views/LoginView.vue'),
    meta: { title: '教师登录', guest: true },
  },
  {
    path: '/',
    component: TeacherLayout,
    redirect: '/dashboard',
    meta: { requiresAuth: true },
    children: [
      { path: 'dashboard', name: 'teacher-dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '教师看板', icon: 'DataLine' } },
      { path: 'courses', name: 'teacher-courses', component: () => import('../views/CoursesView.vue'), meta: { title: '课程管理', icon: 'Reading' } },
      { path: 'live', name: 'teacher-live', component: () => import('../views/LiveView.vue'), meta: { title: '直播管理', icon: 'VideoPlay' } },
      { path: 'students', name: 'teacher-students', component: () => import('../views/StudentsView.vue'), meta: { title: '学员管理', icon: 'User' } },
      { path: 'reports', name: 'teacher-reports', component: () => import('../views/ReportsView.vue'), meta: { title: '投诉举报', icon: 'Warning' } },
      { path: 'income', name: 'teacher-income', component: () => import('../views/IncomeView.vue'), meta: { title: '收益统计', icon: 'Wallet' } },
      { path: 'profile', name: 'teacher-profile', component: () => import('../views/ProfileView.vue'), meta: { title: '讲师资料', icon: 'Avatar' } },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  const authStore = useAuthStore()
  if (to.meta.guest) {
    if (!authStore.isAuthenticated) {
      authStore.logout()
      return true
    }
    try {
      await authStore.ensureTeacher()
      return String(to.query.redirect || '/dashboard')
    } catch {
      return true
    }
  }

  if (to.matched.some((item) => item.meta.requiresAuth)) {
    if (!authStore.isAuthenticated) {
      authStore.logout()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
    try {
      await authStore.ensureTeacher()
    } catch (error) {
      return { path: '/login', query: { redirect: to.fullPath, reason: error.message } }
    }
  }

  return true
})

export default router
