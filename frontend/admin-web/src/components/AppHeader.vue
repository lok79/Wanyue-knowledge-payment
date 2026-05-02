<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Expand, Fold } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { useRuntimeStore } from '../stores/runtime'
import { useWorkspaceStore } from '../stores/workspace'

const emit = defineEmits(['refresh'])

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const runtimeStore = useRuntimeStore()
const workspaceStore = useWorkspaceStore()
const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  baseUrl: runtimeStore.baseUrl,
})

const breadcrumb = computed(() => route.meta.title || '控制台')
const accountInitial = computed(() => authStore.displayName.slice(0, 1).toUpperCase())

function openDialog() {
  form.baseUrl = runtimeStore.baseUrl
  dialogVisible.value = true
}

function saveSettings() {
  saving.value = true
  runtimeStore.saveSettings({ baseUrl: form.baseUrl.trim() })
  workspaceStore.setNotice('success', '连接设置已保存。')
  dialogVisible.value = false
  saving.value = false
}

function logout() {
  authStore.logout()
  workspaceStore.setNotice('info', '已退出登录。')
  router.replace('/login')
}
</script>

<template>
  <header class="header wy-card">
    <div class="header__left">
      <el-button circle :icon="runtimeStore.sidebarCollapsed ? Expand : Fold" @click="runtimeStore.toggleSidebar()" />
      <div>
        <el-breadcrumb separator="/">
          <el-breadcrumb-item>后台管理</el-breadcrumb-item>
          <el-breadcrumb-item>{{ breadcrumb }}</el-breadcrumb-item>
        </el-breadcrumb>
        <div class="header__title">{{ breadcrumb }}</div>
      </div>
    </div>

    <div class="header__right">
      <el-tag v-if="workspaceStore.notice.text" :type="workspaceStore.notice.type === 'error' ? 'danger' : workspaceStore.notice.type === 'success' ? 'success' : 'info'">
        {{ workspaceStore.notice.text }}
      </el-tag>
      <el-dropdown trigger="click">
        <span class="header__account">
          <el-avatar :size="32" :src="authStore.profile?.avatar">{{ accountInitial }}</el-avatar>
          <span>{{ authStore.displayName }}</span>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item disabled>{{ authStore.profile?.roleType || 'ADMIN' }}</el-dropdown-item>
            <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <el-button type="primary" plain @click="openDialog">服务设置</el-button>
      <el-button type="primary" @click="emit('refresh')">刷新当前页</el-button>
    </div>

    <el-dialog v-model="dialogVisible" title="连接设置" width="620px">
      <el-form label-position="top">
        <el-form-item label="网关地址">
          <el-input v-model="form.baseUrl" placeholder="http://localhost:8080" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSettings">保存</el-button>
      </template>
    </el-dialog>
  </header>
</template>

<style scoped>
.header {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  align-items: center;
  padding: 16px 20px;
  border-radius: 18px;
}

.header__left,
.header__right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.header__left {
  min-width: 0;
}

.header__title {
  margin-top: 6px;
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
}

.header__account {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: #334155;
  cursor: pointer;
  outline: none;
}

@media (max-width: 1100px) {
  .header {
    align-items: flex-start;
    flex-direction: column;
  }

  .header__right {
    flex-wrap: wrap;
  }
}
</style>
