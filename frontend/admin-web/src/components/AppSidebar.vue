<script setup>
import { useRoute, useRouter } from 'vue-router'

defineProps({
  menus: {
    type: Array,
    required: true,
  },
  collapsed: {
    type: Boolean,
    default: false,
  },
})

const route = useRoute()
const router = useRouter()

function handleSelect(index) {
  router.push(index)
}
</script>

<template>
  <aside class="sidebar" :class="{ 'sidebar--collapsed': collapsed }">
    <div class="sidebar__brand">
      <div class="sidebar__logo">W</div>
      <div v-if="!collapsed" class="sidebar__meta">
        <strong>Wanyue Admin</strong>
        <span>M09 运营后台</span>
      </div>
    </div>
    <el-scrollbar class="sidebar__scroll">
      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        background-color="transparent"
        text-color="var(--wy-sidebar-ink)"
        active-text-color="#ffffff"
        @select="handleSelect"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-scrollbar>
  </aside>
</template>

<style scoped>
.sidebar {
  height: 100vh;
  min-height: 100vh;
  overflow: hidden;
  background:
    radial-gradient(circle at top, rgba(15, 118, 110, 0.28), transparent 16rem),
    linear-gradient(180deg, #16202c 0%, #111827 100%);
  color: var(--wy-sidebar-ink);
  border-right: 1px solid rgba(255, 255, 255, 0.06);
}

.sidebar__scroll {
  height: calc(100vh - 72px);
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 18px 18px 14px;
}

.sidebar__logo {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #0f766e, #14b8a6);
  color: #fff;
  font-weight: 800;
}

.sidebar__meta {
  display: grid;
  gap: 4px;
}

.sidebar__meta strong {
  color: #fff;
}

.sidebar__meta span {
  font-size: 12px;
  opacity: 0.72;
}

.sidebar--collapsed .sidebar__brand {
  justify-content: center;
  padding: 18px 8px 12px;
}

.sidebar--collapsed .sidebar__logo {
  width: 38px;
  height: 38px;
  border-radius: 13px;
  font-size: 20px;
}

:deep(.el-menu) {
  border-right: 0;
}

:deep(.el-menu-item) {
  margin: 6px 12px;
  border-radius: 12px;
  height: 44px;
  line-height: 44px;
}

:deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, rgba(15, 118, 110, 0.92), rgba(20, 184, 166, 0.82));
}

:deep(.el-menu--collapse) {
  width: 72px;
}

:deep(.el-menu--collapse .el-menu-item) {
  width: 44px;
  height: 44px;
  margin: 9px auto;
  padding: 0;
  display: flex;
  justify-content: center;
  border-radius: 14px;
}

:deep(.el-menu--collapse .el-menu-item .el-icon) {
  margin: 0;
  font-size: 20px;
}

:deep(.el-menu--collapse .el-menu-item.is-active) {
  box-shadow: 0 10px 24px rgba(20, 184, 166, 0.26);
}

:deep(.el-menu--collapse .el-tooltip__trigger) {
  justify-content: center;
}

:deep(.el-scrollbar__bar.is-vertical) {
  display: none;
}
</style>
