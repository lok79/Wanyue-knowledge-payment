<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from '../components/AppHeader.vue'
import AppSidebar from '../components/AppSidebar.vue'
import AppTagsView from '../components/AppTagsView.vue'
import { useRuntimeStore } from '../stores/runtime'
import { useWorkspaceStore } from '../stores/workspace'

const route = useRoute()
const runtimeStore = useRuntimeStore()
const workspaceStore = useWorkspaceStore()

const menus = computed(() => route.matched[0]?.children?.map((item) => ({
  path: item.path.startsWith('/') ? item.path : `/${item.path}`,
  title: item.meta?.title,
  icon: item.meta?.icon,
})) || [])

async function refreshCurrentPage() {
  const path = route.path
  try {
    if (path === '/dashboard') await workspaceStore.loadDashboard()
    if (path === '/users') await workspaceStore.loadUsers({ keyword: '', roleType: '', status: '' })
    if (path === '/courses') await workspaceStore.loadCourses()
    if (path === '/teacher-auth') await workspaceStore.loadTeacherAuth()
    if (path === '/orders') await workspaceStore.loadOrders({ keyword: '', orderStatus: '', refundAuditStatus: 1 })
    if (path === '/reports') await workspaceStore.loadReports({ keyword: '', reportType: '', status: '' })
    if (path === '/home-banners') await workspaceStore.loadHomeBanners()
    if (path === '/content') await workspaceStore.loadNews()
    if (path === '/config') await workspaceStore.loadConfig()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  }
}
</script>

<template>
  <el-container class="layout">
    <el-aside :width="runtimeStore.sidebarCollapsed ? '72px' : '246px'" class="layout__aside">
      <AppSidebar :menus="menus" :collapsed="runtimeStore.sidebarCollapsed" />
    </el-aside>

    <el-container>
      <el-header class="layout__header">
        <AppHeader @refresh="refreshCurrentPage" />
      </el-header>

      <div class="layout__tags">
        <AppTagsView :menus="menus" @refresh="refreshCurrentPage" />
      </div>

      <el-main class="layout__main">
        <div class="layout__content">
          <router-view />
        </div>
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100vh;
}

.layout__aside {
  transition: width 0.2s ease;
  background: var(--wy-sidebar-bg);
  align-self: stretch;
  position: sticky;
  top: 0;
  height: 100vh;
  flex-shrink: 0;
  overflow: hidden;
}

.layout__header {
  height: auto;
  padding: 18px 20px 0;
  background: transparent;
}

.layout__tags {
  padding: 10px 20px 0;
}

.layout__main {
  padding: 18px 20px 24px;
}

.layout__content {
  max-width: var(--wy-page-max);
}
</style>
