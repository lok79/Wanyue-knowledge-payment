import { createRouter, createWebHistory } from 'vue-router'
import AdminLayout from '../layouts/AdminLayout.vue'
import { useAuthStore } from '../stores/auth'

const routes = [
  {
    path: '/login',
    name: 'admin-login',
    component: () => import('../views/LoginView.vue'),
    meta: { title: '后台登录', guest: true },
  },
  {
    path: '/',
    component: AdminLayout,
    redirect: '/dashboard',
    meta: { requiresAuth: true },
    children: [
      { path: 'dashboard', name: 'admin-dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '数据看板', icon: 'DataLine' } },
      { path: 'users', name: 'admin-users', component: () => import('../views/UsersView.vue'), meta: { title: '用户管理', icon: 'User' } },
      { path: 'courses', name: 'admin-courses', component: () => import('../views/CoursesAuditView.vue'), meta: { title: '课程审核', icon: 'Reading' } },
      { path: 'teacher-auth', name: 'admin-teacher-auth', component: () => import('../views/TeacherAuthView.vue'), meta: { title: '讲师认证', icon: 'CircleCheck' } },
      { path: 'orders', name: 'admin-orders', component: () => import('../views/OrdersView.vue'), meta: { title: '订单管理', icon: 'Tickets' } },
      { path: 'live', name: 'admin-live', component: () => import('../views/LiveRoomsView.vue'), meta: { title: '直播管理', icon: 'VideoPlay' } },
      { path: 'reports', name: 'admin-reports', component: () => import('../views/ReportsView.vue'), meta: { title: '投诉举报', icon: 'Warning' } },
      { path: 'home-banners', name: 'admin-home-banners', component: () => import('../views/HomeBannersView.vue'), meta: { title: '首页轮播', icon: 'PictureFilled' } },
      { path: 'content', name: 'admin-content', component: () => import('../views/ContentView.vue'), meta: { title: '内容审核', icon: 'Document' } },
      { path: 'config', name: 'admin-config', component: () => import('../views/ConfigView.vue'), meta: { title: '系统配置', icon: 'Setting' } },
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
      await authStore.ensureAdmin()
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
      await authStore.ensureAdmin()
    } catch (error) {
      return { path: '/login', query: { redirect: to.fullPath, reason: error.message } }
    }
  }

  return true
})

export default router
