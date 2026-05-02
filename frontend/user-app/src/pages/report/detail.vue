<template>
  <view class="report-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="举报详情加载中" description="正在同步举报内容、处理结果和申诉进展。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="举报详情加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goList">返回举报记录</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="detail-content fade-up">
        <PageHero title="举报详情" :subtitle="heroSubtitle" />

        <view class="status-card">
          <view class="status-pill" :class="statusClass(detail.status)">{{ statusLabel(detail.status) }}</view>
          <view class="status-title">{{ statusHeadline }}</view>
          <view class="status-desc">{{ statusDescription }}</view>
        </view>

        <view class="detail-card">
          <view class="block-title">举报信息</view>
          <view class="info-row">
            <text>举报对象</text>
            <text>{{ targetTitle(detail) }}</text>
          </view>
          <view class="info-row">
            <text>举报类型</text>
            <text>{{ typeLabel(detail.reportType) }}</text>
          </view>
          <view class="info-row">
            <text>举报原因</text>
            <text>{{ detail.reasonText }}</text>
          </view>
          <view class="info-row">
            <text>提交时间</text>
            <text>{{ formatDateTime(detail.createdAt) }}</text>
          </view>
        </view>

        <view class="detail-card">
          <view class="block-title">举报内容</view>
          <view class="detail-copy">{{ detail.content }}</view>
        </view>

        <view class="detail-card">
          <view class="block-title">举报证据</view>
          <view v-if="detail.evidenceUrls.length" class="evidence-list">
            <view v-for="item in detail.evidenceUrls" :key="item" class="evidence-link" @tap="previewImages(detail.evidenceUrls, item)">{{ item }}</view>
          </view>
          <view v-else class="empty-text">你提交时未上传证据图片。</view>
        </view>

        <view class="detail-card">
          <view class="block-title">处理结果</view>
          <view class="info-row">
            <text>当前状态</text>
            <text>{{ statusLabel(detail.status) }}</text>
          </view>
          <view v-if="detail.handledAt" class="info-row">
            <text>最近处理时间</text>
            <text>{{ formatDateTime(detail.handledAt) }}</text>
          </view>
          <view v-if="detail.adminRemark" class="detail-copy remark-copy">{{ detail.adminRemark }}</view>
          <view v-else class="empty-text">平台暂未填写处理备注。</view>
        </view>

        <view v-if="detail.appealStatus === 1" class="detail-card">
          <view class="block-title">教师申诉</view>
          <view class="info-row">
            <text>申诉状态</text>
            <text>已提交</text>
          </view>
          <view v-if="detail.appealSubmittedAt" class="info-row">
            <text>申诉时间</text>
            <text>{{ formatDateTime(detail.appealSubmittedAt) }}</text>
          </view>
          <view class="detail-copy">{{ detail.appealContent || '讲师未填写申诉说明。' }}</view>
          <view v-if="detail.appealEvidenceUrls.length" class="evidence-list" style="margin-top: 20rpx;">
            <view v-for="item in detail.appealEvidenceUrls" :key="item" class="evidence-link" @tap="previewImages(detail.appealEvidenceUrls, item)">{{ item }}</view>
          </view>
          <view v-else class="empty-text">讲师未上传申诉证据。</view>
        </view>

        <view class="detail-actions">
          <button class="ghost-btn compact-btn" @tap="goList">返回举报记录</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getMyReportDetail } from '@/api/interaction'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { ReportItem } from '@/types/api'

const reportId = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<ReportItem | null>(null)

const heroSubtitle = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.appealStatus === 1 && detail.value.status === 1) {
    return '讲师已提交申诉，当前举报记录正在重新复核中。'
  }
  return '查看举报内容、平台处理结果，以及讲师申诉进展。'
})

const statusHeadline = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.appealStatus === 1 && detail.value.status === 1) {
    return '讲师已申诉，平台正在重新审核这条举报记录'
  }
  if (detail.value.status === 2) {
    return '平台已核实举报成立'
  }
  if (detail.value.status === 3) {
    return '平台已核实，当前未判定举报成立'
  }
  if (detail.value.status === 1) {
    return '平台正在处理中，请留意后续结果'
  }
  return '举报已提交，等待平台受理'
})

const statusDescription = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.appealStatus === 1 && detail.value.appealSubmittedAt) {
    return `申诉提交时间 ${formatDateTime(detail.value.appealSubmittedAt)}`
  }
  return `举报提交时间 ${formatDateTime(detail.value.createdAt)}`
})

onLoad(async (query) => {
  reportId.value = Number(query?.id || 0)
  await loadDetail()
})

async function loadDetail() {
  if (!reportId.value) {
    errorMsg.value = '缺少举报编号，无法打开详情。'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    detail.value = await getMyReportDetail(reportId.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '举报详情加载失败'
  } finally {
    loading.value = false
  }
}

function goList() {
  uni.redirectTo({ url: '/pages/report/list' })
}

function targetTitle(item: ReportItem) {
  return item.reportType === 'COURSE'
    ? (item.targetCourseTitleSnapshot || '课程投诉')
    : (item.targetTeacherNameSnapshot ? `举报老师：${item.targetTeacherNameSnapshot}` : '老师举报')
}

function typeLabel(type: ReportItem['reportType']) {
  return type === 'COURSE' ? '课程投诉' : '老师举报'
}

function statusLabel(status: ReportItem['status']) {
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

function statusClass(status: ReportItem['status']) {
  switch (status) {
    case 1:
      return 'status-pill--processing'
    case 2:
      return 'status-pill--success'
    case 3:
      return 'status-pill--muted'
    default:
      return 'status-pill--pending'
  }
}

function formatDateTime(value: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '刚刚'
}

function previewImages(urls: string[], current: string) {
  if (!urls.length) {
    return
  }
  uni.previewImage({
    urls,
    current,
    fail: () => {
      uni.setClipboardData({
        data: current,
        success: () => uni.showToast({ title: '链接已复制', icon: 'none' }),
      })
    },
  })
}
</script>

<style scoped lang="scss">
.report-detail-page {
  min-height: 100vh;
}

.detail-content {
  margin-top: 14rpx;
}

.status-card,
.detail-card {
  margin-top: 20rpx;
  padding: 28rpx;
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 52rpx rgba(15, 23, 42, 0.05);
}

.status-card {
  background:
    radial-gradient(circle at top right, rgba(22, 163, 74, 0.14), transparent 30%),
    linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(247, 250, 252, 0.96));
}

.status-pill {
  display: inline-flex;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 800;
}

.status-pill--pending {
  background: rgba(10, 132, 255, 0.12);
  color: var(--wy-accent-strong);
}

.status-pill--processing {
  background: rgba(245, 158, 11, 0.14);
  color: #b45309;
}

.status-pill--success {
  background: rgba(34, 197, 94, 0.12);
  color: #15803d;
}

.status-pill--muted {
  background: #eef2f7;
  color: var(--wy-muted);
}

.status-title,
.block-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
}

.status-title {
  margin-top: 18rpx;
}

.status-desc,
.empty-text {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.info-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18rpx;
  margin-top: 20rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
}

.info-row text:last-child {
  color: var(--wy-ink);
  text-align: right;
}

.detail-copy {
  margin-top: 18rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.8;
}

.remark-copy {
  padding: 18rpx;
  border-radius: 22rpx;
  background: #f8fafc;
}

.evidence-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 18rpx;
}

.evidence-link {
  padding: 18rpx;
  border-radius: 22rpx;
  background: #f8fafc;
  color: #2563eb;
  font-size: 24rpx;
  line-height: 1.7;
  word-break: break-all;
}

.detail-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 22rpx;
}

.compact-btn {
  width: auto;
  min-width: 196rpx;
  min-height: 72rpx;
  font-size: 24rpx;
  line-height: 72rpx;
}
</style>
