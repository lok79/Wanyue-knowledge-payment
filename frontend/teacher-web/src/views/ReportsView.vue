<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const activeTab = ref('SELF')
const state = reactive({
  mode: 'empty',
  text: '点击加载投诉举报记录。',
  loading: false,
  appealVisible: false,
  appealSubmitting: false,
})
const currentReport = ref(null)
const appealForm = reactive({ content: '', evidenceText: '' })

const currentList = computed(() => activeTab.value === 'COURSE' ? workspaceStore.reportsCourse : workspaceStore.reportsSelf)

function statusLabel(status) {
  switch (status) {
    case 1:
      return '处理中'
    case 2:
      return '已成立'
    case 3:
      return '不成立'
    default:
      return '待处理'
  }
}

function statusTone(status) {
  switch (status) {
    case 1:
      return 'warning'
    case 2:
      return 'success'
    case 3:
      return 'info'
    default:
      return 'primary'
  }
}

function appealStatusLabel(status) {
  return status === 1 ? '已申诉' : '未申诉'
}

function appealStatusTone(status) {
  return status === 1 ? 'warning' : 'info'
}

function reportTypeLabel(type) {
  return type === 'COURSE' ? '课程投诉' : '老师举报'
}

function targetLabel(item) {
  return item.reportType === 'COURSE'
    ? (item.targetCourseTitleSnapshot || '课程投诉')
    : (item.targetTeacherNameSnapshot || '讲师举报')
}

function evidenceTextToList(value) {
  return String(value || '')
    .split(/\r?\n/)
    .map((item) => item.trim())
    .filter(Boolean)
}

function canAppeal(item) {
  return item?.status === 2 || item?.status === 3
}

function hasAppeal(item) {
  return Number(item?.appealStatus || 0) === 1
}

function canOpenAppeal(item) {
  return canAppeal(item) || hasAppeal(item)
}

function isAppealReadonly(item) {
  return hasAppeal(item)
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载投诉举报记录...'
  try {
    await Promise.all([
      workspaceStore.loadReports('SELF', false),
      workspaceStore.loadReports('COURSE', false),
    ])
    updateState()
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function updateState() {
  const count = currentList.value.length
  if (!workspaceStore.reportsSelf.length && !workspaceStore.reportsCourse.length) {
    state.mode = 'empty'
    state.text = '当前没有与你相关的投诉举报记录。'
    return
  }
  if (!count) {
    state.mode = 'empty'
    state.text = activeTab.value === 'COURSE' ? '当前没有投诉你课程的记录。' : '当前没有举报你本人的记录。'
    return
  }
  state.mode = 'normal'
  state.text = activeTab.value === 'COURSE'
    ? `当前共有 ${count} 条投诉你课程的记录。`
    : `当前共有 ${count} 条举报你本人的记录。`
}

function openAppeal(row) {
  currentReport.value = { ...row }
  appealForm.content = row.appealContent || ''
  appealForm.evidenceText = Array.isArray(row.appealEvidenceUrls) ? row.appealEvidenceUrls.join('\n') : ''
  state.appealVisible = true
}

function closeAppeal() {
  state.appealVisible = false
  currentReport.value = null
  appealForm.content = ''
  appealForm.evidenceText = ''
}

async function submitAppeal() {
  if (!currentReport.value) return
  try {
    state.appealSubmitting = true
    const result = await workspaceStore.appealReport(
      currentReport.value.id,
      {
        content: appealForm.content.trim(),
        evidenceUrls: evidenceTextToList(appealForm.evidenceText),
      },
      activeTab.value,
    )
    currentReport.value = result
    closeAppeal()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.appealSubmitting = false
  }
}

onMounted(() => {
  if (!workspaceStore.reportsSelf.length && !workspaceStore.reportsCourse.length) {
    load()
  } else {
    updateState()
  }
})

watch(activeTab, () => {
  if (!state.loading) updateState()
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">投诉举报</h1>
        <p class="wy-page__desc">查看与自己相关的举报记录，包括举报老师本人，以及投诉自己课程的记录，并支持对处理结果发起申诉。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">刷新记录</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-radio-group v-model="activeTab" size="large" class="report-tabs">
        <el-radio-button label="SELF">
          <span class="report-tab-button">
            <span>举报我本人</span>
            <span class="report-tab-badge">{{ workspaceStore.reportsSelf.length }}</span>
          </span>
        </el-radio-button>
        <el-radio-button label="COURSE">
          <span class="report-tab-button">
            <span>投诉我课程</span>
            <span class="report-tab-badge">{{ workspaceStore.reportsCourse.length }}</span>
          </span>
        </el-radio-button>
      </el-radio-group>
    </el-card>

    <el-card class="wy-card" shadow="never">
      <el-table :data="currentList" border>
        <el-table-column label="举报对象" min-width="220">
          <template #default="{ row }">
            <div style="font-weight:700">{{ targetLabel(row) }}</div>
            <div style="color:#64748b">{{ reportTypeLabel(row.reportType) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="reporterNicknameSnapshot" label="举报人" min-width="120" />
        <el-table-column prop="reasonText" label="原因" min-width="140" />
        <el-table-column label="举报内容" min-width="280">
          <template #default="{ row }">
            <div class="report-content-cell">{{ row.content }}</div>
            <div v-if="row.evidenceUrls?.length" class="report-evidence-count">证据图 {{ row.evidenceUrls.length }} 张</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申诉" width="120">
          <template #default="{ row }">
            <el-tag :type="appealStatusTone(row.appealStatus)">{{ appealStatusLabel(row.appealStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="处理备注" min-width="220">
          <template #default="{ row }">{{ row.adminRemark || '暂无处理备注' }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="提交时间" min-width="180" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="!canOpenAppeal(row)" @click="openAppeal(row)">
              {{ hasAppeal(row) ? '查看申诉' : '提交申诉' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="state.appealVisible" class="report-appeal-dialog" width="820px" destroy-on-close>
      <template #header>
        <div class="report-appeal__header">
          <div>
            <div class="report-appeal__eyebrow">Teacher Appeal</div>
            <h2>{{ currentReport ? targetLabel(currentReport) : '举报申诉' }}</h2>
            <p>{{ currentReport ? `${reportTypeLabel(currentReport.reportType)} · 举报人 ${currentReport.reporterNicknameSnapshot}` : '' }}</p>
          </div>
          <div class="report-appeal__status">
            <el-tag v-if="currentReport" :type="statusTone(currentReport.status)" size="large">{{ statusLabel(currentReport.status) }}</el-tag>
            <el-tag v-if="currentReport" :type="appealStatusTone(currentReport.appealStatus)" size="large">{{ appealStatusLabel(currentReport.appealStatus) }}</el-tag>
          </div>
        </div>
      </template>

      <div v-if="currentReport" class="report-appeal__body">
        <section class="report-appeal__grid">
          <div>
            <span>举报对象</span>
            <strong>{{ targetLabel(currentReport) }}</strong>
          </div>
          <div>
            <span>举报原因</span>
            <strong>{{ currentReport.reasonText }}</strong>
          </div>
          <div>
            <span>提交时间</span>
            <strong>{{ currentReport.createdAt }}</strong>
          </div>
          <div>
            <span>平台结论</span>
            <strong>{{ statusLabel(currentReport.status) }}</strong>
          </div>
        </section>

        <section class="report-appeal__section">
          <div class="report-appeal__section-title">举报内容</div>
          <div class="report-appeal__content">{{ currentReport.content }}</div>
        </section>

        <section class="report-appeal__section">
          <div class="report-appeal__section-title">处理备注</div>
          <div class="report-appeal__content">{{ currentReport.adminRemark || '暂无处理备注' }}</div>
        </section>

        <section class="report-appeal__section">
          <div class="report-appeal__section-title">举报证据</div>
          <div v-if="currentReport.evidenceUrls?.length" class="report-appeal__evidence">
            <a v-for="item in currentReport.evidenceUrls" :key="item" :href="item" target="_blank" rel="noreferrer">{{ item }}</a>
          </div>
          <div v-else class="report-appeal__empty">举报人未上传证据图片</div>
        </section>

        <section class="report-appeal__section">
          <div class="report-appeal__section-title">教师申诉</div>
          <div v-if="currentReport.appealSubmittedAt" class="report-appeal__submitted">
            已提交时间：{{ currentReport.appealSubmittedAt }}
          </div>
          <div v-if="isAppealReadonly(currentReport)" class="report-appeal__tip">该举报记录已完成申诉提交，当前只支持查看，不能再次修改。</div>
          <el-input
            v-model="appealForm.content"
            type="textarea"
            :rows="5"
            maxlength="1000"
            show-word-limit
            :readonly="isAppealReadonly(currentReport)"
            placeholder="请填写申诉说明，例如事实依据、课程材料说明、沟通记录等。"
          />
          <el-input
            v-model="appealForm.evidenceText"
            style="margin-top: 12px"
            type="textarea"
            :rows="4"
            :readonly="isAppealReadonly(currentReport)"
            placeholder="可选：填写申诉证据链接，每行一个 https:// 地址。"
          />
        </section>
      </div>

      <template #footer>
        <div class="report-appeal__footer">
          <el-button @click="closeAppeal">关闭</el-button>
          <el-button v-if="currentReport && !isAppealReadonly(currentReport)" type="primary" :loading="state.appealSubmitting" @click="submitAppeal">提交申诉</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.report-content-cell,
.report-appeal__content {
  color: #475569;
  line-height: 1.8;
}

.report-evidence-count,
.report-appeal__submitted {
  margin-top: 8px;
  color: #9a6a20;
  font-size: 12px;
  font-weight: 700;
}

.report-appeal__tip {
  margin-bottom: 12px;
  color: #b45309;
  font-size: 13px;
}

:deep(.report-appeal-dialog) {
  border-radius: 28px;
  overflow: hidden;
}

:deep(.report-appeal-dialog .el-dialog__header) {
  margin: 0;
  padding: 0;
}

:deep(.report-appeal-dialog .el-dialog__body) {
  padding: 24px 28px 18px;
}

.report-appeal__header {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 28px;
  background:
    radial-gradient(circle at top left, rgba(59, 130, 246, 0.18), transparent 18rem),
    linear-gradient(135deg, #eff6ff 0%, #ffffff 52%, #f8fafc 100%);
}

.report-appeal__eyebrow {
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.report-appeal__header h2 {
  margin: 8px 0 10px;
  color: #0f172a;
  font-size: 30px;
}

.report-appeal__header p {
  margin: 0;
  color: #64748b;
}

.report-appeal__status {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  flex-wrap: wrap;
}

.report-appeal__body {
  display: grid;
  gap: 18px;
}

.report-appeal__grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.report-appeal__grid div,
.report-appeal__section {
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #f8fafc;
  padding: 16px;
}

.report-appeal__grid span {
  display: block;
  color: #94a3b8;
  font-size: 12px;
}

.report-appeal__grid strong {
  display: block;
  margin-top: 8px;
  color: #0f172a;
  line-height: 1.7;
}

.report-appeal__section-title {
  margin-bottom: 12px;
  color: #0f172a;
  font-weight: 800;
}

.report-appeal__evidence {
  display: grid;
  gap: 8px;
}

.report-appeal__evidence a {
  color: #1d4ed8;
  text-decoration: none;
  word-break: break-all;
}

.report-appeal__empty {
  color: #64748b;
}

.report-appeal__footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.report-tab-button {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 112px;
  line-height: 1;
}

.report-tab-badge {
  position: absolute;
  top: -14px;
  right: -18px;
  min-width: 22px;
  height: 22px;
  padding: 0 6px;
  border: 2px solid #fff;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  box-shadow: 0 8px 20px rgba(239, 68, 68, 0.22);
}

:deep(.report-tabs .el-radio-button__inner) {
  position: relative;
  overflow: visible;
  padding: 18px 30px;
}

@media (max-width: 960px) {
  .report-appeal__grid {
    grid-template-columns: 1fr;
  }

  .report-appeal__header {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
