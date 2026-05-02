<template>
  <view class="message-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="消息详情加载中" description="正在整理消息正文和推荐操作。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="消息详情加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goBack">返回消息中心</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="detail-content fade-up">
        <view class="status-card">
          <view class="status-top">
            <view class="status-chip" :class="detail.read ? 'done' : 'new'">{{ detail.read ? '已查看' : '未查看' }}</view>
            <view class="type-chip">{{ bizTypeLabel(detail.bizType) }}</view>
          </view>
          <view class="detail-title">{{ detail.title }}</view>
          <view class="detail-time">{{ formatTime(detail.createdAt) }}</view>
          <view class="status-desc">{{ summaryText }}</view>
        </view>

        <view class="detail-card">
          <view class="block-title">消息正文</view>
          <view class="detail-body">{{ detail.content }}</view>
        </view>

        <view class="detail-card">
          <view class="block-title">处理建议</view>
          <view class="suggestion-text">{{ suggestionText }}</view>
          <view class="tips-list">
            <view v-for="tip in tips" :key="tip" class="tip-item">{{ tip }}</view>
          </view>
        </view>

        <view class="detail-actions">
          <button class="ghost-btn compact-btn" @tap="goBack">返回消息中心</button>
          <button class="secondary-btn compact-btn" @tap="runSecondaryAction">{{ secondaryActionLabel }}</button>
          <button class="primary-btn compact-btn" @tap="runPrimaryAction">{{ primaryActionLabel }}</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getMessageList } from '@/api/interaction'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import { MESSAGE_DETAIL_CACHE_KEY } from '@/constants/storage'
import type { MessageItem } from '@/types/api'

const messageId = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<MessageItem | null>(null)

const summaryText = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.bizType === 'live') {
    return detail.value.bizId
      ? '这条消息已经绑定到具体直播场次，适合直接进入直播间继续查看状态、权限或回放。'
      : '这是一条直播相关通知，建议从直播广场继续查看最新场次状态。'
  }
  if (detail.value.bizType === 'course') {
    return detail.value.bizId
      ? '这条消息已经关联到具体课程，适合直接回到课程详情或学习页继续处理。'
      : '这是一条课程互动通知，建议回课程列表或学习中心继续确认相关动作。'
  }
  if (detail.value.bizType === 'order') {
    return detail.value.bizId
      ? '这条消息已经绑定到具体订单，适合直接确认支付、关闭或退款进度。'
      : '这是一条订单相关通知，建议回订单列表确认当前最新状态。'
  }
  if (detail.value.bizType === 'feedback') {
    return '这条消息通常和问题反馈处理结果有关，适合继续补充问题细节或查看处理进展。'
  }
  if (detail.value.bizType === 'teacher') {
    return detail.value.bizId
      ? '这条消息已经绑定到具体讲师，你可以直接进入讲师主页查看课程合集、直播日历和最新动态。'
      : '这是一条讲师相关互动通知，适合继续回首页或课程页查看讲师推荐。'
  }
  return '这是一条系统通知，建议结合消息正文和处理建议决定下一步动作。'
})

const suggestionText = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.bizType === 'live' && detail.value.bizId) {
    return '建议直接进入直播间，确认当前是未开始、直播中还是已结束，并根据房间里的真实地址继续观看或查看回放。'
  }
  if (detail.value.bizType === 'live') {
    return '建议回到直播广场，优先查看最近开播或你已预约的场次。'
  }
  if (detail.value.bizType === 'feedback') {
    return '如果这条消息和问题反馈有关，建议进入反馈页补充截图、订单号或课程名称，方便继续跟进。'
  }
  if (detail.value.bizType === 'course' && detail.value.bizId) {
    return '建议直接打开这门课程详情页，继续查看课程内容、评论区或收藏状态。'
  }
  if (detail.value.bizType === 'course') {
    return '建议回到课程页继续查看课程、评论区或收藏状态，确认你的互动是否已经生效。'
  }
  if (detail.value.bizType === 'order' && detail.value.bizId) {
    return '建议直接打开这笔订单详情，确认金额、状态、支付结果或退款进度。'
  }
  if (detail.value.bizType === 'order') {
    return '建议打开订单列表确认金额、状态和支付时效，避免待支付订单超时关闭。'
  }
  if (detail.value.bizType === 'teacher') {
    return detail.value.bizId
      ? '建议直接进入讲师主页，围绕这位讲师的课程、直播和最新动态继续停留。'
      : '如果你后续想继续浏览讲师内容，可以从首页推荐位或课程详情的讲师关系区重新进入。'
  }
  return '建议返回首页或消息中心继续查看其他通知，涉及业务处理时可进入对应页面进一步确认。'
})

const tips = computed(() => {
  if (!detail.value) {
    return []
  }
  if (detail.value.bizType === 'live') {
    return [
      '直播消息通常来自预约成功、直播开播或回放可查看等场景。',
      '如果房间显示会员限制，请以直播间里的权限说明为准。',
      '直播结束后，是否可回放取决于房间是否已经配置真实回放地址。',
    ]
  }
  if (detail.value.bizType === 'feedback') {
    return [
      '补充问题描述时，尽量写清课程名称、发生时间和设备环境。',
      '如果涉及支付或订单，请一并提供订单号，处理会更快。',
      '提交后可继续在消息中心关注后续处理结果。',
    ]
  }
  if (detail.value.bizType === 'course') {
    return [
      '课程互动消息通常包括收藏、评论发布、关注讲师等结果通知。',
      '如果没有看到对应内容更新，可以下拉刷新课程页或消息中心。',
      '需要进一步操作时，优先从课程列表重新进入对应页面。',
    ]
  }
  if (detail.value.bizType === 'order') {
    return [
      '待支付订单通常有时效，超时后会自动关闭。',
      '已支付或退款中的订单，建议优先在订单详情里确认最终状态。',
      '如果状态异常，可以通过反馈入口提交问题说明。',
    ]
  }
  if (detail.value.bizType === 'teacher') {
    return [
      '讲师互动消息通常由关注讲师等操作触发。',
      '现在可以直接进入讲师主页，统一查看这位讲师的课程合集、直播日历和最近动态。',
      '如果这位讲师暂时没有更多公开课程，也可以先关注后等待后续动态更新。',
    ]
  }
  return [
    '系统类消息通常用于通知规则变更、处理结果或服务提醒。',
    '建议优先阅读时间较新的消息，避免遗漏最新进展。',
    '如需人工协助，可进入意见反馈页面补充问题。',
  ]
})

const primaryActionLabel = computed(() => {
  if (!detail.value) {
    return '返回首页'
  }
  if (detail.value.bizType === 'live') {
    return detail.value.bizId ? '进入直播间' : '直播广场'
  }
  if (detail.value.bizType === 'feedback') {
    return '提交反馈'
  }
  if (detail.value.bizType === 'course') {
    return detail.value.bizId ? '查看课程' : '去看课程'
  }
  if (detail.value.bizType === 'order') {
    return detail.value.bizId ? '查看订单' : '订单列表'
  }
  if (detail.value.bizType === 'teacher') {
    return detail.value.bizId ? '进入讲师主页' : '去看讲师'
  }
  return '返回首页'
})

const secondaryActionLabel = computed(() => {
  if (!detail.value) {
    return '消息中心'
  }
  if (detail.value.bizType === 'live') {
    return '消息中心'
  }
  if (detail.value.bizType === 'course') {
    return '我的课程'
  }
  if (detail.value.bizType === 'order') {
    return '提交反馈'
  }
  if (detail.value.bizType === 'feedback') {
    return '消息中心'
  }
  if (detail.value.bizType === 'teacher') {
    return '消息中心'
  }
  return '消息中心'
})

onLoad(async (query) => {
  messageId.value = Number(query?.id || 0)
  await loadDetail()
})

async function loadDetail() {
  loading.value = true
  errorMsg.value = ''
  try {
    const cached = uni.getStorageSync(MESSAGE_DETAIL_CACHE_KEY) as MessageItem | undefined
    if (cached?.id && cached.id === messageId.value) {
      detail.value = cached
      return
    }
    if (!messageId.value) {
      throw new Error('缺少消息编号。')
    }
    const data = await getMessageList({ page: 1, pageSize: 100 })
    detail.value = data.list.find((item) => item.id === messageId.value) || null
    if (!detail.value) {
      throw new Error('这条消息暂时无法找到，可能已不在当前消息列表中。')
    }
    uni.setStorageSync(MESSAGE_DETAIL_CACHE_KEY, detail.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : error instanceof Error ? error.message : '消息详情加载失败'
  } finally {
    loading.value = false
  }
}

async function runPrimaryAction() {
  if (!detail.value) {
    return
  }
  if (detail.value.bizType === 'live' && detail.value.bizId) {
    uni.navigateTo({ url: `/pages/live/room?id=${detail.value.bizId}` })
    return
  }
  if (detail.value.bizType === 'live') {
    uni.navigateTo({ url: '/pages/live/square' })
    return
  }
  if (detail.value.bizType === 'feedback') {
    uni.navigateTo({ url: '/pages/feedback/index' })
    return
  }
  if (detail.value.bizType === 'course' && detail.value.bizId) {
    uni.navigateTo({ url: `/pages/course/detail?id=${detail.value.bizId}` })
    return
  }
  if (detail.value.bizType === 'course') {
    uni.reLaunch({ url: '/pages/course/list' })
    return
  }
  if (detail.value.bizType === 'order' && detail.value.bizId) {
    uni.navigateTo({ url: `/pages/order/detail?id=${detail.value.bizId}` })
    return
  }
  if (detail.value.bizType === 'order') {
    uni.navigateTo({ url: '/pages/order/list' })
    return
  }
  if (detail.value.bizType === 'teacher') {
    if (detail.value.bizId) {
      openTeacherHome(detail.value.bizId)
      return
    }
    uni.reLaunch({ url: '/pages/course/home' })
    return
  }
  uni.reLaunch({ url: '/pages/course/home' })
}

function runSecondaryAction() {
  if (!detail.value) {
    goBack()
    return
  }
  if (detail.value.bizType === 'live') {
    goBack()
    return
  }
  if (detail.value.bizType === 'course') {
    uni.navigateTo({ url: '/pages/learn/index' })
    return
  }
  if (detail.value.bizType === 'order') {
    uni.navigateTo({ url: '/pages/feedback/index' })
    return
  }
  goBack()
}

function goBack() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/message/index' }),
  })
}

function openTeacherHome(teacherId: number) {
  if (!teacherId) {
    return
  }
  uni.navigateTo({ url: `/pages/teacher/detail?id=${teacherId}` })
}

function bizTypeLabel(value: string) {
  switch (value) {
    case 'live':
      return '直播消息'
    case 'course':
      return '课程消息'
    case 'order':
      return '订单消息'
    case 'feedback':
      return '反馈消息'
    case 'teacher':
      return '讲师消息'
    default:
      return '系统消息'
  }
}

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '刚刚'
}
</script>

<style scoped lang="scss">
.message-detail-page {
  min-height: 100vh;
}

.detail-content {
  display: flex;
  flex-direction: column;
  gap: 22rpx;
}

.status-card,
.detail-card {
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow);
}

.status-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.status-chip,
.type-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 52rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 800;
}

.status-chip.new {
  background: rgba(10, 132, 255, 0.12);
  color: var(--wy-accent-strong);
}

.status-chip.done {
  background: rgba(34, 197, 94, 0.12);
  color: #15803d;
}

.type-chip {
  background: #eef2f7;
  color: var(--wy-muted);
}

.detail-title {
  margin-top: 18rpx;
  color: var(--wy-ink);
  font-size: 40rpx;
  font-weight: 900;
  line-height: 1.35;
}

.detail-time {
  margin-top: 12rpx;
  color: var(--wy-faint);
  font-size: 24rpx;
}

.status-desc,
.suggestion-text,
.detail-body {
  margin-top: 18rpx;
  color: var(--wy-muted);
  font-size: 27rpx;
  line-height: 1.75;
}

.block-title {
  color: var(--wy-ink);
  font-size: 29rpx;
  font-weight: 800;
}

.tips-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  margin-top: 18rpx;
}

.tip-item {
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: #f8fafc;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.6;
}

.detail-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 12rpx;
}

.compact-btn {
  width: auto;
  min-width: 170rpx;
  min-height: 72rpx;
  padding: 0 26rpx;
  font-size: 24rpx;
  line-height: 72rpx;
}
</style>
