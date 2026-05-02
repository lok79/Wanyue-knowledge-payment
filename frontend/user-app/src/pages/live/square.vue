<template>
  <view class="live-square-page">
    <view class="page-shell">
      <StatePanel
        v-if="loading"
        tone="loading"
        title="直播广场加载中"
        description="正在同步直播状态、预约人数和进入权限。"
      >
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="errorMsg"
        tone="error"
        title="直播广场加载失败"
        :description="errorMsg"
      >
        <template #actions>
          <button class="primary-btn" @tap="loadSquare">重新加载</button>
          <button class="secondary-btn" @tap="goHome">返回首页</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="!items.length"
        tone="empty"
        title="当前还没有可展示的直播"
        description="讲师还没有配置可见场次，稍后再回来看看。"
      >
        <template #actions>
          <button class="primary-btn" @tap="loadSquare">刷新广场</button>
          <button class="secondary-btn" @tap="goHome">返回首页</button>
        </template>
      </StatePanel>

      <view v-else class="fade-up">
        <view class="square-hero">
          <view class="square-hero__top">
            <view>
              <view class="square-eyebrow">LIVE SQUARE</view>
              <view class="square-title">直播广场</view>
              <view class="square-desc">所有卡片都来自真实直播接口，支持直接进入直播间查看状态。</view>
            </view>
            <view class="square-actions">
              <button class="ghost-btn compact-btn" @tap="goBack">返回</button>
              <button class="secondary-btn compact-btn" :disabled="refreshing" @tap="loadSquare">
                {{ refreshing ? '刷新中' : '刷新' }}
              </button>
            </view>
          </view>

          <view class="square-stats">
            <view class="square-stat">
              <text class="square-stat__value">{{ items.length }}</text>
              <text class="square-stat__label">可见场次</text>
            </view>
            <view class="square-stat">
              <text class="square-stat__value">{{ livingLives.length }}</text>
              <text class="square-stat__label">直播中</text>
            </view>
            <view class="square-stat">
              <text class="square-stat__value">{{ upcomingLives.length }}</text>
              <text class="square-stat__label">未开始</text>
            </view>
          </view>
        </view>

        <view v-if="featuredLives.length" class="featured-section">
          <view class="section-head">
            <view>
              <view class="section-title">优先推荐</view>
              <view class="section-desc">按直播状态和更新时间排序，优先展示正在直播和即将开始的场次。</view>
            </view>
          </view>

          <scroll-view class="featured-scroll" scroll-x enable-flex show-scrollbar="false">
            <view class="featured-row">
              <view
                v-for="item in featuredLives"
                :key="`featured-${item.id}`"
                class="featured-card"
                @tap="openRoom(item)"
              >
                <image class="featured-card__cover" :src="resolveCover(item.coverUrl)" mode="aspectFill" />
                <view class="featured-card__overlay" />
                <view class="featured-card__badges">
                  <text class="badge" :class="`badge--status-${item.liveStatus}`">{{ statusLabel(item.liveStatus) }}</text>
                  <text class="badge badge--soft">{{ accessLabel(item.accessType) }}</text>
                </view>
                <view class="featured-card__body">
                  <view class="featured-card__title">{{ item.title }}</view>
                  <view class="featured-card__meta">{{ item.teacherName || '讲师' }} · {{ formatTimeRange(item.startTime, item.endTime) }}</view>
                  <view class="featured-card__foot">
                    <text>{{ formatReservationText(item.reservationCount) }}</text>
                    <text>{{ availabilityLabel(item) }}</text>
                  </view>
                </view>
              </view>
            </view>
          </scroll-view>
        </view>

        <view v-if="priorityLives.length" class="list-section">
          <view class="section-head">
            <view>
              <view class="section-title">与你有关</view>
              <view class="section-desc">这里会优先展示你已预约、你可直接进入或你具备会员权益的直播。</view>
            </view>
          </view>

          <view class="card-list">
            <view
              v-for="item in priorityLives"
              :key="`priority-${item.id}`"
              class="live-card"
              @tap="openRoom(item)"
            >
              <image class="live-card__cover" :src="resolveCover(item.coverUrl)" mode="aspectFill" />
              <view class="live-card__main">
                <view class="live-card__chips">
                  <text class="chip" :class="`chip--status-${item.liveStatus}`">{{ statusLabel(item.liveStatus) }}</text>
                  <text class="chip chip--soft">{{ accessLabel(item.accessType) }}</text>
                  <text v-if="item.reserved" class="chip chip--reserved">已预约</text>
                </view>
                <view class="live-card__title">{{ item.title }}</view>
                <view class="live-card__meta">{{ item.teacherName || '讲师' }} · {{ formatTimeRange(item.startTime, item.endTime) }}</view>
                <view class="live-card__foot">
                  <text>{{ formatReservationText(item.reservationCount) }}</text>
                  <text>{{ availabilityLabel(item) }}</text>
                </view>
              </view>
            </view>
          </view>
        </view>

        <view v-for="section in liveSections" :key="section.key" class="list-section">
          <view class="section-head">
            <view>
              <view class="section-title">{{ section.title }}</view>
              <view class="section-desc">{{ section.description }}</view>
            </view>
            <view class="section-count">{{ section.list.length }}</view>
          </view>

          <view class="card-list">
            <view
              v-for="item in section.list"
              :key="`${section.key}-${item.id}`"
              class="live-card"
              @tap="openRoom(item)"
            >
              <image class="live-card__cover" :src="resolveCover(item.coverUrl)" mode="aspectFill" />
              <view class="live-card__main">
                <view class="live-card__chips">
                  <text class="chip" :class="`chip--status-${item.liveStatus}`">{{ statusLabel(item.liveStatus) }}</text>
                  <text class="chip chip--soft">{{ accessLabel(item.accessType) }}</text>
                  <text v-if="item.reserved" class="chip chip--reserved">已预约</text>
                </view>
                <view class="live-card__title">{{ item.title }}</view>
                <view class="live-card__meta">{{ item.teacherName || '讲师' }} · {{ formatTimeRange(item.startTime, item.endTime) }}</view>
                <view class="live-card__summary">{{ item.summary || defaultSummary(item) }}</view>
                <view class="live-card__foot">
                  <text>{{ formatReservationText(item.reservationCount) }}</text>
                  <text>{{ availabilityLabel(item) }}</text>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onPullDownRefresh } from '@dcloudio/uni-app'
import { getLiveSquare } from '@/api/live'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { LiveSquareItem } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { buildQueryString } from '@/utils/url'

const loading = ref(true)
const refreshing = ref(false)
const errorMsg = ref('')
const items = ref<LiveSquareItem[]>([])

const featuredLives = computed(() => items.value.slice(0, 3))
const livingLives = computed(() => items.value.filter((item) => item.liveStatus === 1))
const upcomingLives = computed(() => items.value.filter((item) => item.liveStatus === 0))
const endedLives = computed(() => items.value.filter((item) => item.liveStatus === 2))
const priorityLives = computed(() => {
  const seen = new Set<number>()
  return items.value.filter((item) => {
    if (seen.has(item.id)) {
      return false
    }
    const matched = item.reserved || item.viewerMember || item.canEnter
    if (matched) {
      seen.add(item.id)
    }
    return matched
  }).slice(0, 4)
})

const liveSections = computed(() => ([
  {
    key: 'living',
    title: '正在直播',
    description: '优先进入可观看中的场次。',
    list: livingLives.value,
  },
  {
    key: 'upcoming',
    title: '即将开始',
    description: '可以先看时间和权限说明，再决定是否预约。',
    list: upcomingLives.value,
  },
  {
    key: 'ended',
    title: '已结束',
    description: '结束场次仍可进入直播间查看回放状态。',
    list: endedLives.value,
  },
]).filter((section) => section.list.length))

onLoad(() => {
  void loadSquare()
})

onPullDownRefresh(async () => {
  await loadSquare()
  uni.stopPullDownRefresh()
})

async function loadSquare() {
  const firstLoad = !items.value.length && !errorMsg.value
  loading.value = firstLoad
  refreshing.value = !firstLoad
  errorMsg.value = ''
  try {
    const response = await getLiveSquare(1, 24)
    items.value = response.list
  } catch (error) {
    if (!items.value.length) {
      errorMsg.value = error instanceof ApiError ? error.message : '直播广场加载失败'
    } else {
      uni.showToast({
        title: error instanceof ApiError ? error.message : '刷新失败',
        icon: 'none',
      })
    }
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

function openRoom(item: LiveSquareItem) {
  uni.navigateTo({ url: `/pages/live/room?id=${item.id}` })
}

function resolveCover(src: string | null) {
  return resolveImageUrl(src || '', 'image')
}

function defaultSummary(item: LiveSquareItem) {
  if (item.liveStatus === 1) {
    return item.canEnter ? '当前可以直接进入直播间。' : '当前正在直播，但需要先满足观看权限。'
  }
  if (item.liveStatus === 0) {
    return item.canReserve ? '当前可预约，开播后可从消息中心或直播广场进入。' : '开播前可先确认权限和开始时间。'
  }
  return '直播已结束，可进入详情页查看是否存在回放入口。'
}

function statusLabel(status: number) {
  return ['未开始', '直播中', '已结束'][status] || '未知状态'
}

function accessLabel(accessType: string) {
  return accessType === 'TEACHER_MEMBER' ? '会员直播' : '公开直播'
}

function availabilityLabel(item: LiveSquareItem) {
  if (item.liveStatus === 1) {
    return item.canEnter ? '可进入' : '需先满足权限'
  }
  if (item.liveStatus === 0) {
    if (item.reserved) {
      return '已预约'
    }
    return item.canReserve ? '可预约' : '待开播'
  }
  return item.canEnter ? '可看回放状态' : '查看详情'
}

function formatReservationText(count: number) {
  return `${count} 人预约`
}

function formatTimeRange(startTime: string, endTime: string | null) {
  const start = formatDateTime(startTime)
  const end = endTime ? formatDateTime(endTime) : '待定'
  return `${start} - ${end}`
}

function formatDateTime(value: string) {
  return value ? value.replace('T', ' ').slice(5, 16) : '待定'
}

function goBack() {
  const pages = getCurrentPages() as Array<{
    route?: string
    options?: Record<string, string | number | boolean | undefined>
  }>
  const currentPage = pages[pages.length - 1]
  const previousPage = pages[pages.length - 2]
  const currentRoute = normalizeRoute(currentPage?.route)
  const previousRoute = normalizeRoute(previousPage?.route)

  if (!previousRoute || previousRoute === currentRoute) {
    goHome()
    return
  }

  const query = buildQueryString(previousPage?.options || {})
  uni.redirectTo({
    url: `${previousRoute}${query ? `?${query}` : ''}`,
    fail: () => {
      goHome()
    },
  })
}

function goHome() {
  uni.reLaunch({ url: '/pages/course/home' })
}

function normalizeRoute(route?: string) {
  if (!route) {
    return ''
  }
  return route.startsWith('/') ? route : `/${route}`
}
</script>

<style scoped lang="scss">
.live-square-page {
  min-height: 100vh;
}

.square-hero,
.featured-section,
.list-section {
  margin-top: 24rpx;
}

.square-hero,
.featured-section,
.live-card,
.featured-card {
  border: 1rpx solid rgba(17, 24, 39, 0.08);
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 18rpx 54rpx rgba(15, 23, 42, 0.06);
}

.square-hero {
  padding: 32rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 114, 94, 0.18), transparent 28%),
    linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(255, 248, 244, 0.98));
}

.featured-section {
  box-sizing: border-box;
  padding: 28rpx;
}

.square-hero__top,
.section-head,
.live-card,
.featured-card__foot,
.live-card__foot,
.square-stats {
  display: flex;
}

.square-hero__top,
.section-head {
  justify-content: space-between;
  gap: 18rpx;
}

.square-eyebrow {
  color: #fb544f;
  font-size: 22rpx;
  font-weight: 800;
  letter-spacing: 2rpx;
}

.square-title {
  margin-top: 12rpx;
  color: var(--wy-ink);
  font-size: 46rpx;
  font-weight: 900;
}

.square-desc,
.section-desc,
.live-card__meta,
.live-card__summary,
.featured-card__meta,
.featured-card__foot,
.live-card__foot {
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.6;
}

.square-desc {
  margin-top: 14rpx;
}

.square-actions {
  display: flex;
  gap: 14rpx;
  align-items: flex-start;
}

.compact-btn {
  min-width: 144rpx;
  min-height: 70rpx;
  padding: 0 22rpx;
  font-size: 23rpx;
  line-height: 70rpx;
}

.square-stats {
  gap: 16rpx;
  margin-top: 26rpx;
}

.square-stat {
  flex: 1;
  padding: 22rpx 20rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.76);
  border: 1rpx solid rgba(251, 84, 79, 0.08);
}

.square-stat__value,
.section-count {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.square-stat__label {
  display: block;
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.section-title {
  color: var(--wy-ink);
  font-size: 32rpx;
  font-weight: 900;
}

.section-desc {
  margin-top: 10rpx;
}

.section-count {
  min-width: 58rpx;
  text-align: right;
}

.featured-scroll {
  margin-top: 20rpx;
  white-space: nowrap;
}

.featured-row {
  display: inline-flex;
  gap: 16rpx;
  padding-right: 10rpx;
}

.featured-card {
  position: relative;
  width: 610rpx;
  min-height: 340rpx;
  overflow: hidden;
}

.featured-card__cover,
.featured-card__overlay {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.featured-card__overlay {
  background: linear-gradient(180deg, rgba(17, 24, 39, 0.06), rgba(17, 24, 39, 0.62));
}

.featured-card__badges {
  position: absolute;
  left: 20rpx;
  top: 20rpx;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}

.badge,
.chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 800;
}

.badge {
  color: #fff;
  background: rgba(17, 24, 39, 0.28);
}

.badge--soft {
  color: #ffe7c5;
  background: rgba(255, 189, 105, 0.22);
}

.badge--status-0,
.chip--status-0 {
  background: rgba(255, 191, 73, 0.18);
  color: #a85e00;
}

.badge--status-1,
.chip--status-1 {
  background: rgba(34, 197, 94, 0.18);
  color: #15803d;
}

.badge--status-2,
.chip--status-2 {
  background: rgba(100, 116, 139, 0.16);
  color: #475569;
}

.chip--soft {
  background: rgba(10, 132, 255, 0.1);
  color: #0a84ff;
}

.chip--reserved {
  background: rgba(251, 84, 79, 0.1);
  color: #fb544f;
}

.featured-card__body {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  padding: 22rpx;
  color: #fff;
}

.featured-card__title,
.live-card__title {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 900;
  line-height: 1.35;
}

.featured-card__title {
  color: #fff;
  font-size: 34rpx;
}

.featured-card__meta {
  margin-top: 10rpx;
  color: rgba(255, 255, 255, 0.82);
}

.featured-card__foot {
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 16rpx;
  color: rgba(255, 255, 255, 0.88);
}

.card-list {
  display: grid;
  gap: 16rpx;
  margin-top: 20rpx;
}

.live-card {
  gap: 18rpx;
  padding: 18rpx;
}

.live-card__cover {
  width: 210rpx;
  height: 156rpx;
  border-radius: 24rpx;
  background: #f3f4f6;
  flex-shrink: 0;
}

.live-card__main {
  flex: 1;
  min-width: 0;
}

.live-card__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}

.live-card__title {
  margin-top: 14rpx;
  word-break: break-word;
}

.live-card__meta,
.live-card__summary {
  margin-top: 10rpx;
}

.live-card__foot {
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 14rpx;
}
</style>
