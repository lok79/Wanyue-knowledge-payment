<template>
  <view class="pay-result-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在确认支付结果" :description="loadingDesc">
        <template #actions>
          <button class="secondary-btn" disabled>同步中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="支付结果同步失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadStatus(true)">重新同步</button>
          <button class="secondary-btn" @tap="goHome">返回首页</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!orderNo" tone="empty" title="缺少订单信息" description="没有拿到订单号，无法确认支付结果。">
        <template #actions>
          <button class="primary-btn" @tap="goHome">返回首页</button>
          <button class="secondary-btn" @tap="goCourseList">继续选课</button>
        </template>
      </StatePanel>

      <view v-else class="result-card fade-up" :class="resultClass">
        <view class="result-mark">{{ resultMark }}</view>
        <view class="result-title">{{ resultTitle }}</view>
        <view class="result-desc">{{ resultDesc }}</view>

        <view v-if="status" class="result-meta">
          <view class="meta-row">
            <text>订单号</text>
            <text>{{ status.orderNo }}</text>
          </view>
          <view class="meta-row">
            <text>支付方式</text>
            <text>{{ channelLabel }}</text>
          </view>
          <view class="meta-row">
            <text>支付金额</text>
            <text>{{ formatPriceCent(status.payAmountCent) }}</text>
          </view>
          <view class="meta-row">
            <text>支付单号</text>
            <text>{{ status.payNo || payNo || '--' }}</text>
          </view>
          <view class="meta-row">
            <text>权益状态</text>
            <text>{{ status.accessGranted ? '已发放' : '同步中' }}</text>
          </view>
        </view>

        <view class="result-actions">
          <button v-if="isSuccess" class="primary-btn compact-btn" @tap="goLearn">去学习</button>
          <button v-if="isPending" class="primary-btn compact-btn" :disabled="refreshing" @tap="loadStatus(true)">{{ refreshing ? '刷新中' : '刷新状态' }}</button>
          <button v-if="canRetry" class="primary-btn compact-btn" @tap="retryPay">重新支付</button>
          <button class="secondary-btn compact-btn" @tap="goHome">返回首页</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { getPayOrderStatus, reconcileAlipayOrder, reconcileWechatOrder } from '@/api/pay'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { PayOrderStatusResponse } from '@/types/api'
import { formatPriceCent } from '@/utils/trade'

type PayChannel = 'WECHAT' | 'ALIPAY' | ''

const orderNo = ref('')
const payNo = ref('')
const loading = ref(true)
const refreshing = ref(false)
const errorMsg = ref('')
const channelHint = ref<PayChannel>('')
const status = ref<PayOrderStatusResponse | null>(null)
let pollTimer: ReturnType<typeof setTimeout> | null = null
let pollCount = 0
let pageEnteredAt = 0
const WECHAT_CALLBACK_GRACE_MS = 8000
const ALIPAY_CALLBACK_GRACE_MS = 8000

const isSuccess = computed(() => status.value?.payStatus === 2 || status.value?.orderStatus === 1)
const isPending = computed(() => !!status.value && status.value.orderStatus === 0 && (status.value.payStatus === 0 || status.value.payStatus === 1))
const canRetry = computed(() => !!status.value && status.value.orderStatus === 0 && status.value.payStatus === 3)
const resultClass = computed(() => isSuccess.value ? 'success' : canRetry.value ? 'failed' : 'pending')
const resultMark = computed(() => isSuccess.value ? '✓' : canRetry.value ? '!' : '…')
const channelLabel = computed(() => {
  const currentChannel = inferChannel(status.value)
  return currentChannel === 'WECHAT' ? '微信支付' : currentChannel === 'ALIPAY' ? '支付宝支付' : '待确认'
})
const loadingDesc = computed(() => channelLabel.value === '微信支付'
  ? '系统正在等待微信支付通知，必要时会主动查单补偿。'
  : '系统正在等待支付宝通知，必要时会主动查单补偿。')
const resultTitle = computed(() => {
  if (isSuccess.value) {
    return '支付成功'
  }
  if (canRetry.value) {
    return '支付未完成'
  }
  return '等待支付确认'
})
const resultDesc = computed(() => {
  if (isSuccess.value) {
    return status.value?.accessGranted ? '课程访问权益已发放，可以开始学习。' : '支付已成功，课程权益正在发放。'
  }
  if (canRetry.value) {
    return channelLabel.value === '微信支付' ? '微信支付未完成或已取消，可以重新发起支付。' : '支付宝返回失败或支付已取消，可以重新发起支付。'
  }
  return channelLabel.value === '微信支付'
    ? '微信支付通知可能有短暂延迟，本页会自动刷新，也可点击刷新触发主动查单补偿。'
    : '支付宝通知可能有短暂延迟，本页会自动刷新，也可点击刷新触发主动查单补偿。'
})

onLoad((query) => {
  orderNo.value = String(query?.orderNo || '')
  payNo.value = String(query?.payNo || '')
  pageEnteredAt = Date.now()
  pollCount = 0
  if (query?.channel === 'WECHAT' || query?.channel === 'ALIPAY') {
    channelHint.value = query.channel as PayChannel
  }
  loadStatus()
})

onUnload(() => {
  stopPolling()
})

async function loadStatus(forceReconcile = false) {
  if (!orderNo.value) {
    loading.value = false
    return
  }
  refreshing.value = true
  errorMsg.value = ''
  try {
    const current = await getPayOrderStatus(orderNo.value)
    status.value = current
    const currentChannel = inferChannel(current)
    if (current.orderStatus === 0 && (current.payStatus === 0 || current.payStatus === 1)) {
      if (currentChannel === 'WECHAT' && (forceReconcile || shouldAutoReconcileWechat())) {
        status.value = await reconcileWechatOrder(orderNo.value)
      } else if (currentChannel === 'ALIPAY' && (forceReconcile || shouldAutoReconcileAlipay())) {
        status.value = await reconcileAlipayOrder(orderNo.value)
      }
    }
    schedulePolling()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '支付结果同步失败'
    stopPolling()
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

function shouldAutoReconcileWechat() {
  return Date.now() - pageEnteredAt >= WECHAT_CALLBACK_GRACE_MS
}

function shouldAutoReconcileAlipay() {
  return Date.now() - pageEnteredAt >= ALIPAY_CALLBACK_GRACE_MS
}

function inferChannel(current: PayOrderStatusResponse | null | undefined): PayChannel {
  if (current?.channel === 1) {
    return 'WECHAT'
  }
  if (current?.channel === 2) {
    return 'ALIPAY'
  }
  return channelHint.value
}

function schedulePolling() {
  stopPolling()
  if (!isPending.value || pollCount >= 12) {
    return
  }
  pollCount += 1
  pollTimer = setTimeout(() => {
    loadStatus()
  }, 2500)
}

function stopPolling() {
  if (!pollTimer) {
    return
  }
  clearTimeout(pollTimer)
  pollTimer = null
}

function retryPay() {
  const suffix = inferChannel(status.value)
  const channelQuery = suffix ? `&channel=${suffix}` : ''
  uni.redirectTo({ url: `/pages/pay/confirm?orderNo=${encodeURIComponent(orderNo.value)}${channelQuery}` })
}

function goLearn() {
  const courseId = status.value?.items[0]?.courseId
  if (courseId) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${courseId}` })
    return
  }
  goCourseList()
}

function goHome() {
  uni.reLaunch({ url: '/pages/course/home' })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}
</script>

<style scoped lang="scss">
.pay-result-page {
  min-height: 100vh;
}

.result-card {
  margin-top: 16rpx;
  padding: 42rpx 30rpx;
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 22rpx 60rpx rgba(15, 23, 42, 0.06);
}

.result-card.success {
  background:
    radial-gradient(circle at top right, rgba(34, 197, 94, 0.22), transparent 28%),
    rgba(255, 255, 255, 0.96);
}

.result-card.pending {
  background:
    radial-gradient(circle at top right, rgba(245, 158, 11, 0.2), transparent 28%),
    rgba(255, 255, 255, 0.96);
}

.result-card.failed {
  background:
    radial-gradient(circle at top right, rgba(239, 68, 68, 0.18), transparent 28%),
    rgba(255, 255, 255, 0.96);
}

.result-mark {
  display: flex;
  width: 112rpx;
  height: 112rpx;
  align-items: center;
  justify-content: center;
  border-radius: 36rpx;
  background: #111827;
  color: #fff;
  font-size: 58rpx;
  font-weight: 900;
}

.success .result-mark {
  background: linear-gradient(135deg, #16a34a, #15803d);
}

.pending .result-mark {
  background: linear-gradient(135deg, #f59e0b, #d97706);
}

.failed .result-mark {
  background: linear-gradient(135deg, #ef4444, #b91c1c);
}

.result-title {
  margin-top: 28rpx;
  color: var(--wy-ink);
  font-size: 40rpx;
  font-weight: 900;
}

.result-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 26rpx;
  line-height: 1.7;
}

.result-meta {
  margin-top: 30rpx;
  padding: 22rpx;
  border-radius: 24rpx;
  background: #f8fafc;
}

.meta-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  margin-top: 14rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.meta-row:first-child {
  margin-top: 0;
}

.meta-row text:last-child {
  max-width: 420rpx;
  color: var(--wy-ink);
  text-align: right;
  word-break: break-all;
}

.result-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 14rpx;
  margin-top: 30rpx;
}

.compact-btn {
  width: auto;
  min-width: 168rpx;
  min-height: 72rpx;
  font-size: 24rpx;
  line-height: 72rpx;
}
</style>
