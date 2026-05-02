<template>
  <view class="pay-confirm-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在打开支付台" description="订单金额和支付状态正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="支付台加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadStatus">重新加载</button>
          <button class="secondary-btn" @tap="goOrders">返回订单</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!status || !status.items.length" tone="empty" title="没有可支付的订单" description="当前订单不存在或课程明细为空，请返回订单列表重新确认。">
        <template #actions>
          <button class="primary-btn" @tap="goOrders">返回订单</button>
          <button class="secondary-btn" @tap="goCourseList">继续选课</button>
        </template>
      </StatePanel>

      <view v-else class="pay-content fade-up">
        <view class="pay-hero">
          <view class="pay-tag">{{ environmentTag }}</view>
          <view class="pay-amount">{{ formatPriceCent(status.payAmountCent) }}</view>
          <view class="pay-desc">{{ payHint }}</view>
        </view>

        <view class="pay-card">
          <view class="block-title">支付方式</view>

          <view class="method-row selected">
            <view class="method-icon alipay">支</view>
            <view class="method-main">
              <view class="method-title">支付宝支付</view>
              <view class="method-desc">当前环境可直接跳转支付宝 H5 收银台。</view>
            </view>
            <view class="method-check">当前可用</view>
          </view>
        </view>

        <view class="pay-card">
          <view class="block-title">订单课程</view>
          <view class="course-list">
            <view v-for="item in status.items" :key="item.courseId" class="course-row">
              <view class="course-title">{{ item.courseTitle }}</view>
              <view class="course-price">{{ formatPriceCent(item.priceCent) }}</view>
            </view>
          </view>
        </view>

        <view class="pay-card">
          <view class="block-title">支付说明</view>
          <view class="pay-note">{{ payNotePrimary }}</view>
          <view class="pay-note">{{ payNoteSecondary }}</view>
        </view>
      </view>
    </view>

    <view v-if="status && status.items.length" class="pay-bar">
      <view>
        <view class="bar-amount">{{ formatPriceCent(status.payAmountCent) }}</view>
        <view class="bar-note">订单号 {{ shortOrderNo }}</view>
      </view>
      <button class="pay-btn" :disabled="paying || status.orderStatus !== 0" @tap="startPay">
        {{ payButtonText }}
      </button>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { createAlipayPrepay, getPayOrderStatus } from '@/api/pay'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { PayOrderStatusResponse } from '@/types/api'
import { formatPriceCent } from '@/utils/trade'
const environmentTag = 'H5 支付台'

const orderNo = ref('')
const loading = ref(true)
const errorMsg = ref('')
const paying = ref(false)
const status = ref<PayOrderStatusResponse | null>(null)
const stopSaleModalShown = ref(false)

const shortOrderNo = computed(() => orderNo.value.length > 10 ? `${orderNo.value.slice(0, 6)}...${orderNo.value.slice(-4)}` : orderNo.value)
const payHint = computed(() => {
  if (!status.value) {
    return ''
  }
  if (status.value.orderStatus === 1 || status.value.payStatus === 2) {
    return '订单已支付，课程权益正在同步。'
  }
  if (status.value.orderStatus === 2) {
    return status.value.statusMessage || '订单已关闭，无法继续支付。'
  }
  return '确认课程与金额后，点击下方按钮跳转支付宝收银台。'
})
const payButtonText = computed(() => {
  if (paying.value) {
    return '支付中'
  }
  if (status.value?.orderStatus === 1 || status.value?.payStatus === 2) {
    return '已支付'
  }
  if (status.value?.orderStatus === 2) {
    return '已关闭'
  }
  return '支付宝支付'
})
const payNotePrimary = computed(() => '支付宝支付成功后，系统会优先接收平台回调；如果回调延迟，结果页会主动查单补偿。')
const payNoteSecondary = computed(() => '支付宝支付完成后会返回支付结果页，如果仍显示处理中，可以继续点击刷新触发主动查单。')

onLoad((query) => {
  orderNo.value = String(query?.orderNo || '')
})

onShow(() => {
  void loadStatus()
})

async function loadStatus() {
  if (!orderNo.value) {
    errorMsg.value = '缺少订单号，无法进入支付台。'
    loading.value = false
    return false
  }
  loading.value = true
  errorMsg.value = ''
  try {
    status.value = await getPayOrderStatus(orderNo.value)
    if (await handleStopSaleClosure(status.value)) {
      return true
    }
    if (status.value.payStatus === 2 || status.value.orderStatus === 1) {
      uni.redirectTo({ url: `/pages/pay/result?orderNo=${encodeURIComponent(orderNo.value)}` })
    }
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '支付台加载失败'
  } finally {
    loading.value = false
  }
  return false
}

async function startPay() {
  if (!status.value || status.value.orderStatus !== 0 || paying.value) {
    return
  }
  paying.value = true
  try {
    await startAlipayPay()
  } catch (error) {
    const handledStopSale = await loadStatus()
    if (!handledStopSale) {
      uni.showToast({ title: error instanceof ApiError ? error.message : '支付未完成', icon: 'none' })
    }
  } finally {
    paying.value = false
  }
}

async function startAlipayPay() {
  const prepay = await createAlipayPrepay(orderNo.value)
  redirectToAlipay(prepay.payUrl)
}

function redirectToAlipay(payUrl: string) {
  window.location.href = payUrl
}

function isStopSaleClosed(currentStatus: PayOrderStatusResponse) {
  return currentStatus.orderStatus === 2 && !!currentStatus.statusMessage && currentStatus.statusMessage.includes('停售')
}

async function handleStopSaleClosure(currentStatus: PayOrderStatusResponse) {
  if (!isStopSaleClosed(currentStatus) || stopSaleModalShown.value) {
    return false
  }
  stopSaleModalShown.value = true
  await new Promise<void>((resolve) => {
    uni.showModal({
      title: '课程已停售',
      content: '该课程已停售，当前订单已自动关闭。点击确认后将返回首页。',
      showCancel: false,
      success: () => resolve(),
      fail: () => resolve(),
    })
  })
  uni.reLaunch({ url: '/pages/course/home' })
  return true
}

function goOrders() {
  uni.redirectTo({ url: '/pages/order/list' })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}
</script>

<style scoped lang="scss">
.pay-confirm-page {
  min-height: 100vh;
  padding-bottom: 168rpx;
}

.pay-content {
  margin-top: 14rpx;
}

.pay-hero,
.pay-card {
  padding: 28rpx;
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 52rpx rgba(15, 23, 42, 0.05);
}

.pay-card {
  margin-top: 20rpx;
}

.pay-hero {
  background:
    radial-gradient(circle at 86% 10%, rgba(22, 119, 255, 0.22), transparent 28%),
    linear-gradient(145deg, rgba(242, 247, 255, 0.98), rgba(255, 255, 255, 0.96));
}

.pay-tag {
  display: inline-flex;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(22, 119, 255, 0.12);
  color: #0958d9;
  font-size: 22rpx;
  font-weight: 800;
}

.pay-amount {
  margin-top: 24rpx;
  color: var(--wy-ink);
  font-size: 58rpx;
  font-weight: 900;
}

.pay-desc,
.pay-note {
  margin-top: 14rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.block-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
}

.method-row {
  display: flex;
  align-items: center;
  gap: 18rpx;
  margin-top: 20rpx;
  padding: 22rpx;
  border: 2rpx solid rgba(148, 163, 184, 0.22);
  border-radius: 26rpx;
  background: rgba(248, 250, 252, 0.92);
}

.method-row.selected {
  border-color: rgba(22, 119, 255, 0.28);
  background: rgba(239, 246, 255, 0.82);
}

.method-row.disabled {
  opacity: 0.6;
}

.method-icon {
  display: flex;
  width: 58rpx;
  height: 58rpx;
  align-items: center;
  justify-content: center;
  border-radius: 18rpx;
  color: #fff;
  font-size: 30rpx;
  font-weight: 900;
}

.method-icon.wechat {
  background: #07c160;
}

.method-icon.alipay {
  background: #1677ff;
}

.method-main {
  flex: 1;
}

.method-title {
  color: var(--wy-ink);
  font-size: 29rpx;
  font-weight: 800;
}

.method-desc {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
  line-height: 1.5;
}

.method-check {
  color: #1677ff;
  font-size: 23rpx;
  font-weight: 800;
  text-align: right;
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 18rpx;
}

.course-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  padding: 18rpx;
  border-radius: 22rpx;
  background: #f8fafc;
}

.course-title {
  flex: 1;
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.45;
}

.course-price {
  color: #d9480f;
  font-size: 27rpx;
  font-weight: 800;
}

.pay-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  padding: 22rpx 28rpx calc(22rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid rgba(17, 24, 39, 0.08);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(20rpx);
}

.bar-amount {
  color: #d9480f;
  font-size: 38rpx;
  font-weight: 900;
}

.bar-note {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.pay-btn {
  min-width: 220rpx;
  min-height: 92rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #1677ff, #0958d9);
  color: #fff;
  font-size: 28rpx;
  font-weight: 800;
  line-height: 92rpx;
}
</style>
