<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const filters = reactive({ keyword: '', reportType: '', status: '' })
const state = reactive({ mode: 'empty', text: '请输入筛选条件后查询投诉举报记录。', loading: false, detailLoading: false, processing: false })
const activeBucket = ref('todo')
const detailVisible = ref(false)
const currentReport = ref(null)
const processForm = reactive({ status: 1, adminRemark: '' })

const bucketOptions = [
  { key: 'todo', label: '需处理' },
  { key: 'done', label: '已处理' },
]

const statusOptions = computed(() => (
  activeBucket.value === 'todo'
    ? [
        { label: '待处理', value: '0' },
        { label: '处理中', value: '1' },
      ]
    : [
        { label: '已成立', value: '2' },
        { label: '不成立', value: '3' },
      ]
))

const bucketCounts = computed(() => ({
  todo: workspaceStore.reports.filter((item) => item.status === 0 || item.status === 1).length,
  done: workspaceStore.reports.filter((item) => item.status === 2 || item.status === 3).length,
}))

const displayReports = computed(() => workspaceStore.reports.filter((item) => (
  activeBucket.value === 'todo'
    ? item.status === 0 || item.status === 1
    : item.status === 2 || item.status === 3
)))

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

function isReportLocked(item) {
  return item?.status === 2 || item?.status === 3
}

function needsReaudit(item) {
  return item?.status === 1 && item?.appealStatus === 1
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在查询投诉举报记录...'
  try {
    await workspaceStore.loadReports(filters, false)
    updateStateText()
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function updateStateText() {
  const count = displayReports.value.length
  const bucketLabel = activeBucket.value === 'todo' ? '需处理' : '已处理'
  state.mode = count ? 'normal' : 'empty'
  state.text = count ? `当前分区共有 ${count} 条${bucketLabel}投诉举报记录。` : `当前没有${bucketLabel}投诉举报记录。`
}

async function switchBucket(bucket) {
  activeBucket.value = bucket
  const allowed = activeBucket.value === 'todo' ? ['0', '1', ''] : ['2', '3', '']
  if (!allowed.includes(filters.status)) {
    filters.status = ''
  }
  await load()
}

async function openDetail(row) {
  detailVisible.value = true
  state.detailLoading = true
  try {
    currentReport.value = await workspaceStore.loadReportDetail(row.id)
    processForm.status = currentReport.value.status === 0 ? 1 : currentReport.value.status
    processForm.adminRemark = currentReport.value.adminRemark || ''
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
    detailVisible.value = false
  } finally {
    state.detailLoading = false
  }
}

function closeDetail() {
  detailVisible.value = false
  currentReport.value = null
  processForm.status = 1
  processForm.adminRemark = ''
}

async function submitProcess() {
  if (!currentReport.value) return
  try {
    state.processing = true
    await workspaceStore.processReport(currentReport.value.id, processForm.status, processForm.adminRemark.trim())
    closeDetail()
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.processing = false
  }
}

onMounted(() => {
  load()
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">投诉举报</h1>
        <p class="wy-page__desc">默认优先展示需处理工单，待处理与处理中归入同一处理池，已处理记录单独查看。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">刷新列表</el-button>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <div class="report-buckets">
        <button
          v-for="item in bucketOptions"
          :key="item.key"
          type="button"
          class="report-bucket"
          :class="{ 'report-bucket--active': activeBucket === item.key }"
          @click="switchBucket(item.key)"
        >
          <span>{{ item.label }}</span>
          <strong>{{ bucketCounts[item.key] }}</strong>
        </button>
      </div>
    </el-card>

    <el-card class="wy-card" shadow="never">
      <div class="report-filter">
        <el-input v-model="filters.keyword" placeholder="老师名、课程名、举报人" clearable />
        <el-select v-model="filters.reportType" placeholder="类型" clearable>
          <el-option label="课程投诉" value="COURSE" />
          <el-option label="老师举报" value="TEACHER" />
        </el-select>
        <el-select v-model="filters.status" placeholder="状态" clearable>
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" :loading="state.loading" @click="load">查询</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table :data="displayReports" border>
        <el-table-column prop="id" label="工单号" width="100" />
        <el-table-column label="举报对象" min-width="220">
          <template #default="{ row }">
            <div style="font-weight:700">{{ targetLabel(row) }}</div>
            <div style="color:#64748b">{{ row.targetTeacherNameSnapshot || '未知讲师' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ reportTypeLabel(row.reportType) }}</template>
        </el-table-column>
        <el-table-column prop="reporterNicknameSnapshot" label="举报人" width="120" />
        <el-table-column prop="reasonText" label="原因" min-width="140" />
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
        <el-table-column prop="createdAt" label="创建时间" min-width="180" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openDetail(row)">查看处理</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="detailVisible" class="report-detail-dialog" width="860px" :show-close="false" destroy-on-close>
      <template #header>
        <div class="report-detail__header">
          <div>
            <div class="report-detail__eyebrow">Report Ticket</div>
            <h2>{{ currentReport ? targetLabel(currentReport) : '投诉举报详情' }}</h2>
            <p>{{ currentReport ? `${reportTypeLabel(currentReport.reportType)} · 举报人 ${currentReport.reporterNicknameSnapshot}` : '' }}</p>
          </div>
          <el-tag v-if="currentReport" :type="statusTone(currentReport.status)" size="large">{{ statusLabel(currentReport.status) }}</el-tag>
        </div>
      </template>

      <div v-loading="state.detailLoading" class="report-detail__body">
        <template v-if="currentReport">
          <section class="report-detail__grid">
            <div>
              <span>举报对象</span>
              <strong>{{ targetLabel(currentReport) }}</strong>
            </div>
            <div>
              <span>讲师</span>
              <strong>{{ currentReport.targetTeacherNameSnapshot || '未知讲师' }}</strong>
            </div>
            <div>
              <span>举报原因</span>
              <strong>{{ currentReport.reasonText }}</strong>
            </div>
            <div>
              <span>创建时间</span>
              <strong>{{ currentReport.createdAt }}</strong>
            </div>
          </section>

          <section class="report-detail__section">
            <div class="report-detail__section-title">举报内容</div>
            <div class="report-detail__content">{{ currentReport.content }}</div>
          </section>

          <section class="report-detail__section">
            <div class="report-detail__section-title">证据图片</div>
            <div v-if="currentReport.evidenceUrls?.length" class="report-detail__evidence">
              <a v-for="item in currentReport.evidenceUrls" :key="item" :href="item" target="_blank" rel="noreferrer">{{ item }}</a>
            </div>
            <div v-else class="report-detail__empty">未上传证据图片</div>
          </section>

          <section class="report-detail__section">
            <div class="report-detail__section-title">教师申诉</div>
            <div v-if="currentReport.appealStatus === 1">
              <div class="report-detail__appeal-meta">
                <el-tag :type="appealStatusTone(currentReport.appealStatus)">{{ appealStatusLabel(currentReport.appealStatus) }}</el-tag>
                <span>{{ currentReport.appealSubmittedAt || '刚刚提交' }}</span>
              </div>
              <div class="report-detail__content">{{ currentReport.appealContent || '未填写申诉说明' }}</div>
              <div v-if="currentReport.appealEvidenceUrls?.length" class="report-detail__evidence" style="margin-top: 12px">
                <a v-for="item in currentReport.appealEvidenceUrls" :key="item" :href="item" target="_blank" rel="noreferrer">{{ item }}</a>
              </div>
              <div v-else class="report-detail__empty" style="margin-top: 12px">未上传申诉证据</div>
            </div>
            <div v-else class="report-detail__empty">讲师暂未提交申诉</div>
          </section>

          <section class="report-detail__section">
            <div class="report-detail__section-title">处理结果</div>
            <div v-if="needsReaudit(currentReport)" class="report-detail__recheck-tip">讲师已发起申诉，该工单已重新进入复核流程，请再次审核处理结果。</div>
            <div v-if="isReportLocked(currentReport)" class="report-detail__lock-tip">该工单已完成定性，处理结果已锁定，不可再次修改。</div>
            <el-select v-model="processForm.status" style="width: 180px" :disabled="isReportLocked(currentReport)">
              <el-option label="处理中" :value="1" />
              <el-option label="已成立" :value="2" />
              <el-option label="不成立" :value="3" />
            </el-select>
            <el-input
              v-model="processForm.adminRemark"
              style="margin-top:12px"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              :readonly="isReportLocked(currentReport)"
              placeholder="请输入处理备注，用户和老师都会看到处理结果摘要。"
            />
          </section>
        </template>
      </div>

      <template #footer>
        <div class="report-detail__footer">
          <el-button @click="closeDetail">关闭</el-button>
          <el-button v-if="currentReport && !isReportLocked(currentReport)" type="primary" :loading="state.processing" @click="submitProcess">保存处理结果</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.report-buckets {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.report-bucket {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border: 1px solid #dbe4f0;
  border-radius: 16px;
  background: #f8fafc;
  color: #475569;
  cursor: pointer;
  transition: all 0.2s ease;
}

.report-bucket span {
  font-weight: 700;
}

.report-bucket strong {
  min-width: 22px;
  color: #0f172a;
}

.report-bucket--active {
  border-color: rgba(37, 99, 235, 0.28);
  background: rgba(37, 99, 235, 0.1);
  color: #1d4ed8;
}

.report-bucket--active strong {
  color: #1d4ed8;
}

.report-filter {
  display: grid;
  gap: 12px;
  grid-template-columns: minmax(220px, 1.6fr) 180px 180px auto;
  align-items: end;
}

:deep(.report-detail-dialog) {
  border-radius: 28px;
  overflow: hidden;
}

:deep(.report-detail-dialog .el-dialog__header) {
  margin: 0;
  padding: 0;
}

:deep(.report-detail-dialog .el-dialog__body) {
  padding: 24px 28px 18px;
}

.report-detail__header {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 28px;
  background:
    radial-gradient(circle at top left, rgba(15, 118, 110, 0.18), transparent 18rem),
    linear-gradient(135deg, #edf8f7 0%, #ffffff 52%, #f8fafc 100%);
}

.report-detail__eyebrow {
  color: #0f766e;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.report-detail__header h2 {
  margin: 8px 0 10px;
  color: #0f172a;
  font-size: 30px;
}

.report-detail__header p {
  margin: 0;
  color: #64748b;
}

.report-detail__body {
  display: grid;
  gap: 18px;
  min-height: 320px;
}

.report-detail__grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.report-detail__grid div,
.report-detail__section {
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #f8fafc;
  padding: 16px;
}

.report-detail__grid span {
  display: block;
  color: #94a3b8;
  font-size: 12px;
}

.report-detail__grid strong {
  display: block;
  margin-top: 8px;
  color: #0f172a;
  line-height: 1.7;
}

.report-detail__section-title {
  margin-bottom: 12px;
  color: #0f172a;
  font-weight: 800;
}

.report-detail__content {
  color: #475569;
  line-height: 1.8;
}

.report-detail__appeal-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  color: #64748b;
  font-size: 13px;
}

.report-detail__lock-tip {
  margin-bottom: 12px;
  color: #b45309;
  font-size: 13px;
}

.report-detail__recheck-tip {
  margin-bottom: 12px;
  color: #1d4ed8;
  font-size: 13px;
}

.report-detail__evidence {
  display: grid;
  gap: 8px;
}

.report-detail__evidence a {
  color: #0f766e;
  text-decoration: none;
  word-break: break-all;
}

.report-detail__empty {
  color: #64748b;
}

.report-detail__footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 960px) {
  .report-filter,
  .report-detail__grid {
    grid-template-columns: 1fr;
  }

  .report-detail__header {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
