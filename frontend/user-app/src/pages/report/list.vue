<template>
  <view class="report-list-page">
    <view class="page-shell">
      <PageHero title="我的举报记录" subtitle="查看自己提交的课程投诉和老师举报处理进展。" />

      <StatePanel v-if="loading" tone="loading" title="举报记录加载中" description="正在同步你提交过的投诉举报记录。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="举报记录加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadReports">重新加载</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!items.length" tone="empty" title="还没有举报记录" description="你发起的投诉课程和举报老师记录会集中显示在这里。">
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">去课程列表</button>
        </template>
      </StatePanel>

      <view v-else class="report-list fade-up">
        <view v-for="item in items" :key="item.id" class="report-card" @tap="openDetail(item.id)">
          <view class="report-card__head">
            <view class="report-card__title">{{ targetTitle(item) }}</view>
            <view class="status-pill" :class="statusClass(item.status)">{{ statusLabel(item.status) }}</view>
          </view>
          <view class="report-card__meta">
            <text>{{ typeLabel(item.reportType) }}</text>
            <text>·</text>
            <text>{{ item.reasonText }}</text>
          </view>
          <view class="report-card__content">{{ item.content }}</view>
          <view v-if="item.adminRemark" class="report-card__remark">处理备注：{{ item.adminRemark }}</view>
          <view class="report-card__footer">
            <text>{{ formatTime(item.createdAt) }}</text>
            <text class="report-card__action">查看详情</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { getMyReports } from '@/api/interaction'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { ReportItem } from '@/types/api'

const loading = ref(true)
const errorMsg = ref('')
const items = ref<ReportItem[]>([])

onShow(loadReports)

async function loadReports() {
  loading.value = true
  errorMsg.value = ''
  try {
    const data = await getMyReports({ page: 1, pageSize: 50 })
    items.value = data.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '举报记录加载失败'
  } finally {
    loading.value = false
  }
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

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '刚刚'
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function openDetail(id: number) {
  uni.navigateTo({ url: `/pages/report/detail?id=${id}` })
}
</script>

<style scoped lang="scss">
.report-list-page {
  min-height: 100vh;
}

.report-list {
  margin-top: 24rpx;
}

.report-card {
  padding: 24rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 12rpx 34rpx rgba(15, 23, 42, 0.04);
}

.report-card + .report-card {
  margin-top: 16rpx;
}

.report-card__head {
  display: flex;
  justify-content: space-between;
  gap: 16rpx;
  align-items: flex-start;
}

.report-card__title {
  flex: 1;
  color: var(--wy-ink);
  font-size: 31rpx;
  font-weight: 800;
  line-height: 1.5;
}

.report-card__meta {
  display: flex;
  gap: 10rpx;
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
  flex-wrap: wrap;
}

.report-card__content,
.report-card__remark {
  margin-top: 14rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.report-card__remark {
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: #f8fafc;
}

.report-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 16rpx;
  color: var(--wy-faint);
  font-size: 22rpx;
}

.report-card__action {
  color: #2563eb;
  font-weight: 700;
}

.status-pill {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  white-space: nowrap;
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
</style>
