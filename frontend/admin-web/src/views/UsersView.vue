<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const filters = reactive({ keyword: '', roleType: '', status: '' })
const state = reactive({ mode: 'empty', text: '请输入筛选条件后查询用户。', loading: false })
const authStatus = { 0: '未认证', 1: '待审核', 2: '已通过', 3: '已驳回' }
const actionDialogVisible = ref(false)
const currentUser = ref(null)
const actionForm = reactive({ reason: '违规操作', loading: false })
const isBanning = computed(() => currentUser.value?.status === 1)
const actionTitle = computed(() => (isBanning.value ? '封禁用户' : '解除封禁'))
const actionDescription = computed(() => (
  isBanning.value
    ? '封禁后该账号将无法继续登录和访问前后端业务，请填写明确原因并确认执行。'
    : '解除封禁后，该账号将恢复登录和业务访问权限。'
))

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在查询用户...'
  try {
    const result = await workspaceStore.loadUsers(filters, false)
    state.mode = workspaceStore.users.length ? 'normal' : 'empty'
    state.text = workspaceStore.users.length ? `共 ${result.total} 个用户。` : '没有匹配用户。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function openStatusDialog(user) {
  currentUser.value = user
  actionForm.reason = user.status === 1 ? '违规操作' : '后台解封'
  actionDialogVisible.value = true
}

function closeStatusDialog() {
  actionDialogVisible.value = false
  currentUser.value = null
  actionForm.reason = '违规操作'
  actionForm.loading = false
}

async function submitStatusAction() {
  if (!currentUser.value) return
  const reason = isBanning.value ? actionForm.reason.trim() : '后台解封'
  if (isBanning.value && !reason) {
    workspaceStore.setNotice('error', '请填写封禁原因。')
    return
  }
  try {
    actionForm.loading = true
    await workspaceStore.banUser(currentUser.value, isBanning.value, reason)
    closeStatusDialog()
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    actionForm.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.users.length) {
    load()
  } else {
    state.mode = 'normal'
    state.text = `当前已加载 ${workspaceStore.users.length} 个用户。`
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">用户管理</h1>
        <p class="wy-page__desc">支持按手机号、昵称、角色和状态筛选。危险操作二次确认，后端接口和按钮权限都要求 ADMIN。</p>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <div class="wy-form-inline">
        <el-input v-model="filters.keyword" placeholder="手机号或昵称" clearable />
        <el-select v-model="filters.roleType" placeholder="角色" clearable>
          <el-option label="STUDENT" value="STUDENT" />
          <el-option label="TEACHER" value="TEACHER" />
          <el-option label="ADMIN" value="ADMIN" />
        </el-select>
        <el-select v-model="filters.status" placeholder="状态" clearable>
          <el-option label="正常" value="1" />
          <el-option label="封禁" value="0" />
        </el-select>
        <el-button type="primary" :loading="state.loading" @click="load">查询用户</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table :data="workspaceStore.users" border>
        <el-table-column label="用户" min-width="220">
          <template #default="{ row }">
            <div style="font-weight:700">{{ row.nickname }}</div>
            <div style="color:#64748b">{{ row.mobile || '未绑定' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="roleType" label="角色" width="120" />
        <el-table-column label="认证" width="120">
          <template #default="{ row }">{{ authStatus[row.teacherAuthStatus] || row.teacherAuthStatus }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '正常' : '封禁' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="注册时间" min-width="180" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button :type="row.status === 1 ? 'danger' : 'primary'" link @click="openStatusDialog(row)">
              {{ row.status === 1 ? '封禁' : '解封' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="actionDialogVisible" class="user-action-dialog" width="640px" :show-close="false" destroy-on-close>
      <template #header>
        <div class="user-action__header">
          <div>
            <div class="user-action__eyebrow">Account Control</div>
            <h2>{{ actionTitle }}</h2>
            <p>{{ actionDescription }}</p>
          </div>
          <div class="user-action__badge" :class="{ 'user-action__badge--danger': isBanning }">
            {{ isBanning ? 'Danger' : 'Restore' }}
          </div>
        </div>
      </template>

      <div v-if="currentUser" class="user-action__body">
        <section class="user-action__profile">
          <el-avatar class="user-action__avatar" :size="64" :src="currentUser.avatar || undefined">
            {{ currentUser.nickname?.slice(0, 1) || '用' }}
          </el-avatar>
          <div>
            <h3>{{ currentUser.nickname }}</h3>
            <p>{{ currentUser.mobile || '未绑定手机号' }} · {{ currentUser.roleType }}</p>
          </div>
          <el-tag :type="currentUser.status === 1 ? 'success' : 'danger'">
            {{ currentUser.status === 1 ? '当前正常' : '当前封禁' }}
          </el-tag>
        </section>

        <section class="user-action__grid">
          <div>
            <span>认证状态</span>
            <strong>{{ authStatus[currentUser.teacherAuthStatus] || currentUser.teacherAuthStatus }}</strong>
          </div>
          <div>
            <span>注册时间</span>
            <strong>{{ currentUser.createdAt }}</strong>
          </div>
        </section>

        <section v-if="isBanning" class="user-action__section">
          <div class="user-action__section-title">封禁原因</div>
          <el-input
            v-model="actionForm.reason"
            type="textarea"
            :rows="4"
            maxlength="100"
            show-word-limit
            placeholder="请输入本次封禁原因，例如：多次违规操作、恶意刷单、发布违规内容。"
          />
        </section>

        <section v-else class="user-action__section user-action__section--notice">
          <div class="user-action__section-title">解封说明</div>
          <p>本次操作将按“后台解封”记录。确认后，用户可重新登录并恢复课程、订单等业务访问。</p>
        </section>
      </div>

      <template #footer>
        <div class="user-action__footer">
          <el-button @click="closeStatusDialog">取消</el-button>
          <el-button
            :type="isBanning ? 'danger' : 'primary'"
            :loading="actionForm.loading"
            :disabled="isBanning && !actionForm.reason.trim()"
            @click="submitStatusAction"
          >
            {{ isBanning ? '确认封禁' : '确认解封' }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
:deep(.user-action-dialog) {
  border-radius: 28px;
  overflow: hidden;
}

:deep(.user-action-dialog .el-dialog__header) {
  margin: 0;
  padding: 0;
}

:deep(.user-action-dialog .el-dialog__body) {
  padding: 24px 28px 18px;
}

.user-action__header {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 28px;
  background:
    radial-gradient(circle at top left, rgba(239, 68, 68, 0.18), transparent 18rem),
    linear-gradient(135deg, #fff7ed 0%, #ffffff 52%, #eff6ff 100%);
}

.user-action__eyebrow {
  color: #c2410c;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.user-action__header h2 {
  margin: 8px 0 10px;
  color: #0f172a;
  font-size: 30px;
}

.user-action__header p {
  margin: 0;
  max-width: 420px;
  color: #64748b;
  line-height: 1.7;
}

.user-action__badge {
  height: fit-content;
  padding: 10px 16px;
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.12);
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.1em;
  text-transform: uppercase;
}

.user-action__badge--danger {
  background: rgba(220, 38, 38, 0.12);
  color: #b91c1c;
}

.user-action__body {
  display: grid;
  gap: 18px;
}

.user-action__profile {
  display: flex;
  align-items: center;
  gap: 14px;
}

.user-action__avatar {
  width: 64px;
  height: 64px;
  flex: 0 0 64px;
  background: linear-gradient(135deg, #0f172a, #334155);
  color: #fff;
  font-size: 28px;
  font-weight: 800;
  border: 1px solid rgba(148, 163, 184, 0.2);
  box-shadow: 0 12px 24px rgba(15, 23, 42, 0.14);
}

:deep(.user-action__avatar img) {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.user-action__profile h3 {
  margin: 0;
  color: #0f172a;
  font-size: 20px;
}

.user-action__profile p {
  margin: 6px 0 0;
  color: #64748b;
}

.user-action__grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.user-action__grid div,
.user-action__section {
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #f8fafc;
  padding: 16px;
}

.user-action__grid span {
  display: block;
  color: #94a3b8;
  font-size: 12px;
}

.user-action__grid strong {
  display: block;
  margin-top: 8px;
  color: #1e293b;
}

.user-action__section-title {
  margin-bottom: 12px;
  color: #0f172a;
  font-weight: 800;
}

.user-action__section--notice {
  background: linear-gradient(135deg, #eff6ff, #ffffff);
  border-color: #bfdbfe;
}

.user-action__section--notice p {
  margin: 0;
  color: #475569;
  line-height: 1.8;
}

.user-action__footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 760px) {
  .user-action__header,
  .user-action__profile {
    flex-direction: column;
    align-items: flex-start;
  }

  .user-action__grid {
    grid-template-columns: 1fr;
  }
}
</style>
