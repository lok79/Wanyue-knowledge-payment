<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载待审认证。', loading: false })
const detailVisible = ref(false)
const currentItem = ref(null)
const auditForm = reactive({ remark: '' })

const certFiles = computed(() => currentItem.value?.certFiles || [])

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载讲师认证...'
  try {
    const result = await workspaceStore.loadTeacherAuth(false)
    state.mode = workspaceStore.teacherAuths.length ? 'normal' : 'empty'
    state.text = workspaceStore.teacherAuths.length ? `共 ${result.total} 条待审认证。` : '暂无待审讲师认证。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function openDetail(item) {
  currentItem.value = item
  auditForm.remark = ''
  detailVisible.value = true
}

async function audit(item, action) {
  const remark = action === 'REJECT'
    ? auditForm.remark.trim()
    : (auditForm.remark.trim() || '通过')
  if (action === 'REJECT' && !remark) return
  try {
    await workspaceStore.auditTeacherAuth(item.id, action, remark)
    detailVisible.value = false
    await Promise.all([load(), workspaceStore.loadDashboard(false)])
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  }
}

onMounted(() => {
  if (!workspaceStore.teacherAuths.length) load()
  else {
    state.mode = 'normal'
    state.text = `当前已加载 ${workspaceStore.teacherAuths.length} 条认证。`
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">讲师认证</h1>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">加载待审认证</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="auth-grid">
      <el-card v-for="item in workspaceStore.teacherAuths" :key="item.id" class="wy-card" shadow="hover">
        <div class="auth-card__head">
          <div>
            <div class="auth-card__name">{{ item.realName }}</div>
            <div class="auth-card__meta">
              用户：{{ item.nickname }}<br>
              手机：{{ item.mobile || '未绑定' }}<br>
              简介：{{ item.intro }}<br>
              提交：{{ item.createdAt }}
            </div>
          </div>
          <el-tag type="warning">待认证</el-tag>
        </div>
        <div class="auth-card__actions">
          <el-button type="primary" plain @click="openDetail(item)">查看资料</el-button>
          <el-button type="primary" @click="openDetail(item)">审核处理</el-button>
        </div>
      </el-card>
    </div>

    <el-dialog v-model="detailVisible" class="auth-detail-dialog" width="880px" :show-close="false">
      <template #header>
        <div class="auth-dialog__header">
          <div>
            <h2>{{ currentItem?.realName || '讲师资料' }}</h2>
            <p>{{ currentItem?.nickname }} · {{ currentItem?.mobile || '未绑定手机号' }}</p>
          </div>
          <el-tag type="warning" size="large">待认证</el-tag>
        </div>
      </template>

      <div v-if="currentItem" class="auth-dialog__body">
        <section class="auth-profile">
          <div class="auth-avatar">{{ currentItem.realName?.slice(0, 1) || '讲' }}</div>
          <div>
            <h3>{{ currentItem.realName }}</h3>
            <p>{{ currentItem.intro || '暂无简介' }}</p>
          </div>
        </section>

        <section class="auth-info-grid">
          <div>
            <span>申请用户</span>
            <strong>{{ currentItem.nickname }}</strong>
          </div>
          <div>
            <span>手机号</span>
            <strong>{{ currentItem.mobile || '未绑定' }}</strong>
          </div>
          <div>
            <span>提交时间</span>
            <strong>{{ currentItem.createdAt }}</strong>
          </div>
          <div>
            <span>材料数量</span>
            <strong>{{ certFiles.length }} 份</strong>
          </div>
        </section>

        <section class="auth-materials">
          <div class="auth-section-title">认证材料</div>
          <div v-if="certFiles.length" class="auth-materials__grid">
            <a v-for="(url, index) in certFiles" :key="url" class="auth-material" :href="url" target="_blank" rel="noreferrer">
              <span>材料 {{ index + 1 }}</span>
              <strong>{{ url }}</strong>
              <em>点击打开原文件</em>
            </a>
          </div>
          <el-empty v-else description="暂无材料" />
        </section>

        <section class="auth-audit">
          <div class="auth-section-title">审核意见</div>
          <el-input
            v-model="auditForm.remark"
            type="textarea"
            :rows="4"
            placeholder="通过可不填；驳回时请填写明确原因，例如：资料不清晰，请补充教师资格证明。"
          />
        </section>
      </div>

      <template #footer>
        <div class="auth-dialog__footer">
          <el-button @click="detailVisible = false">关闭</el-button>
          <el-button type="danger" plain @click="audit(currentItem, 'REJECT')">驳回认证</el-button>
          <el-button type="primary" @click="audit(currentItem, 'PASS')">认证通过</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.auth-grid {
  display: grid;
  gap: 16px;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.auth-card__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.auth-card__name {
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
}

.auth-card__meta {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.8;
}

.auth-card__actions {
  margin-top: 16px;
  display: flex;
  gap: 10px;
}

:deep(.auth-detail-dialog) {
  border-radius: 24px;
  overflow: hidden;
}

:deep(.auth-detail-dialog .el-dialog__header) {
  margin: 0;
  padding: 0;
}

:deep(.auth-detail-dialog .el-dialog__body) {
  padding: 22px 28px;
}

.auth-dialog__header {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 28px;
  background:
    radial-gradient(circle at 12% 20%, rgba(15, 118, 110, 0.18), transparent 18rem),
    linear-gradient(135deg, #f0fdfa 0%, #f8fafc 58%, #eef2ff 100%);
}

.auth-dialog__eyebrow {
  color: #0f766e;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.auth-dialog__header h2 {
  margin: 8px 0;
  color: #0f172a;
  font-size: 32px;
}

.auth-dialog__header p {
  margin: 0;
  color: #64748b;
}

.auth-dialog__body {
  display: grid;
  gap: 18px;
}

.auth-profile {
  display: flex;
  gap: 16px;
  align-items: center;
}

.auth-avatar {
  width: 64px;
  height: 64px;
  border-radius: 20px;
  display: grid;
  place-items: center;
  color: #fff;
  background: linear-gradient(135deg, #0f766e, #14b8a6);
  font-size: 28px;
  font-weight: 900;
}

.auth-profile h3 {
  margin: 0;
  color: #0f172a;
  font-size: 20px;
}

.auth-profile p {
  margin: 6px 0 0;
  color: #64748b;
}

.auth-info-grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.auth-info-grid div {
  padding: 14px;
  border-radius: 16px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.auth-info-grid span {
  display: block;
  color: #94a3b8;
  font-size: 12px;
}

.auth-info-grid strong {
  display: block;
  margin-top: 8px;
  color: #1e293b;
}

.auth-section-title {
  margin-bottom: 10px;
  color: #0f172a;
  font-weight: 800;
}

.auth-materials__grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.auth-material {
  display: grid;
  gap: 8px;
  min-height: 112px;
  padding: 16px;
  border: 1px solid #dbeafe;
  border-radius: 18px;
  background: linear-gradient(135deg, #eff6ff, #ffffff);
  color: inherit;
  text-decoration: none;
}

.auth-material span {
  color: #2563eb;
  font-weight: 800;
}

.auth-material strong {
  color: #334155;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.auth-material em {
  color: #64748b;
  font-style: normal;
}

.auth-dialog__footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 1280px) {
  .auth-grid,
  .auth-info-grid,
  .auth-materials__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .auth-grid,
  .auth-info-grid,
  .auth-materials__grid {
    grid-template-columns: 1fr;
  }
}
</style>
