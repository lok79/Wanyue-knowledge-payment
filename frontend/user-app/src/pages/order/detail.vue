<template>
  <view class="order-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在打开订单详情" description="订单状态、金额和课程明细正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="订单详情加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goOrders">返回订单列表</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="detail-content fade-up">
        <view class="status-card">
          <view class="status-badge" :class="badgeClass">{{ displayStatusLabel }}</view>
          <view class="status-title">{{ statusTitle }}</view>
          <view v-if="showPendingCountdown" class="status-desc">
            {{ expiredChecking ? '正在同步订单关闭状态...' : `剩余支付时间 ${formatRemainingSeconds(countdownSeconds)}` }}
          </view>
          <view v-else class="status-desc">{{ statusDesc }}</view>
        </view>

        <view class="detail-card">
          <view class="block-title">订单信息</view>
          <view class="info-row">
            <text>订单号</text>
            <text class="copyable" @tap="copyOrderNo">{{ detail.orderNo }}</text>
          </view>
          <view class="info-row">
            <text>创建时间</text>
            <text>{{ formatDateTime(detail.createdAt) }}</text>
          </view>
          <view class="info-row">
            <text>更新时间</text>
            <text>{{ formatDateTime(detail.updatedAt) }}</text>
          </view>
          <view class="info-row">
            <text>课程数量</text>
            <text>{{ detail.courseCount }} 门</text>
          </view>
        </view>

        <view class="detail-card">
          <view class="block-title">课程明细</view>
          <view class="detail-items">
            <view v-for="item in detail.items" :key="`${detail.id}-${item.courseId}`" class="detail-item">
              <view class="detail-item-title">{{ item.courseTitle }}</view>
              <view class="detail-item-price">{{ formatPriceCent(item.priceCent) }}</view>
            </view>
          </view>
        </view>

        <view class="detail-card">
          <view class="block-title">金额汇总</view>
          <view class="info-row">
            <text>订单总额</text>
            <text>{{ formatPriceCent(detail.totalAmountCent) }}</text>
          </view>
          <view class="info-row emphasis">
            <text>应付金额</text>
            <text>{{ formatPriceCent(detail.payAmountCent) }}</text>
          </view>
        </view>

        <view v-if="detail.refundApply" class="detail-card">
          <view class="block-title">退款进度</view>
          <view class="info-row">
            <text>申请原因</text>
            <text>{{ detail.refundApply.reasonLabel }}</text>
          </view>
          <view class="info-row">
            <text>当前状态</text>
            <text>{{ refundStatusText(detail.refundApply) }}</text>
          </view>
          <view class="info-row">
            <text>申请时间</text>
            <text>{{ formatDateTime(detail.refundApply.appliedAt) }}</text>
          </view>
          <view v-if="detail.refundApply.auditRemark" class="info-row">
            <text>审核备注</text>
            <text>{{ detail.refundApply.auditRemark }}</text>
          </view>
          <view v-if="detail.refundApply.failReason" class="info-row">
            <text>失败原因</text>
            <text>{{ detail.refundApply.failReason }}</text>
          </view>
        </view>

        <view class="detail-actions">
          <button class="ghost-btn compact-btn" @tap="goOrders">返回订单列表</button>
          <button
            v-if="detail.refundable"
            class="secondary-btn compact-btn"
            :disabled="applyingRefund"
            @tap="selectRefundReason"
          >
            {{ applyingRefund ? '申请中' : '申请退款' }}
          </button>
          <button
            v-if="detail.orderStatus === 0 && countdownSeconds > 0 && !expiredChecking"
            class="primary-btn compact-btn"
            @tap="goPay"
          >
            继续支付
          </button>
          <button
            v-if="detail.closable && countdownSeconds > 0 && !expiredChecking"
            class="secondary-btn compact-btn"
            :disabled="closing"
            @tap="confirmClose"
          >
            {{ closing ? '关闭中' : '关闭订单' }}
          </button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { applyRefund, closeOrder, getOrderDetail } from '@/api/order'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { OrderDetail, RefundApplySummary } from '@/types/api'
import {
  formatDateTime,
  formatPriceCent,
  formatRemainingSeconds,
  getOrderDisplayStatusLabel,
  getOrderDisplayStatusTone,
} from '@/utils/trade'

const orderId = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<OrderDetail | null>(null)
const closing = ref(false)
const applyingRefund = ref(false)
const countdownSeconds = ref(0)
const expiredChecking = ref(false)
let countdownTimer: ReturnType<typeof setInterval> | null = null
let expiredCheckTimer: ReturnType<typeof setTimeout> | null = null

const refundReasonOptions: Array<{ label: string; code: RefundApplySummary['reasonCode'] }> = [
  { label: '课程难度太大', code: 'TOO_DIFFICULT' },
  { label: '课程与预期不符', code: 'NOT_AS_EXPECTED' },
  { label: '近期无时间学习', code: 'NO_TIME_TO_LEARN' },
  { label: '内容质量不满意', code: 'CONTENT_QUALITY' },
  { label: '其他原因', code: 'OTHER' },
]

const badgeClass = computed(() => getOrderDisplayStatusTone(detail.value?.orderStatus ?? -1, detail.value?.refundApply))
const displayStatusLabel = computed(() => getOrderDisplayStatusLabel(detail.value?.orderStatus ?? -1, detail.value?.refundApply))
const showPendingCountdown = computed(() => detail.value?.orderStatus === 0 && !detail.value?.refundApply)
const statusTitle = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.refundApply) {
    if (detail.value.refundApply.auditStatus === 1) {
      return '退款申请已提交，等待管理员审核'
    }
    if (detail.value.refundApply.auditStatus === 3) {
      return '退款申请已被驳回，可重新发起申请'
    }
    if (detail.value.refundApply.refundStatus === 1) {
      return '退款审核已通过，系统正在处理退款'
    }
    if (detail.value.refundApply.refundStatus === 2) {
      return '退款已完成，课程访问权限已回收'
    }
    if (detail.value.refundApply.refundStatus === 3) {
      return '退款处理失败，请联系管理员'
    }
  }
  if (detail.value.orderStatus === 0) {
    return expiredChecking.value ? '正在确认订单是否已关闭' : '订单已创建，请尽快完成支付'
  }
  if (detail.value.orderStatus === 2) {
    return '订单已超时关闭'
  }
  if (detail.value.orderStatus === 3) {
    return '订单已退款，课程访问权限已回收'
  }
  return '订单状态已更新'
})
const statusDesc = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.refundApply) {
    if (detail.value.refundApply.auditStatus === 1) {
      return `申请时间 ${formatDateTime(detail.value.refundApply.appliedAt)}`
    }
    if (detail.value.refundApply.auditStatus === 3) {
      return `驳回时间 ${formatDateTime(detail.value.refundApply.auditedAt || detail.value.refundApply.updatedAt)}`
    }
    if (detail.value.refundApply.refundStatus === 1) {
      return `审核时间 ${formatDateTime(detail.value.refundApply.auditedAt || detail.value.refundApply.updatedAt)}`
    }
    if (detail.value.refundApply.refundStatus === 2) {
      return `退款时间 ${formatDateTime(detail.value.refundApply.refundedAt || detail.value.refundApply.updatedAt)}`
    }
    if (detail.value.refundApply.refundStatus === 3) {
      return `失败时间 ${formatDateTime(detail.value.refundApply.updatedAt)}`
    }
  }
  return `创建时间 ${formatDateTime(detail.value.createdAt)}`
})

onLoad(async (query) => {
  orderId.value = Number(query?.id || 0)
  await loadDetail()
})

onUnload(() => {
  stopCountdown()
  stopExpiredCheckTimer()
})

async function loadDetail() {
  if (!orderId.value) {
    errorMsg.value = '缺少订单编号，无法打开详情。'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    detail.value = await getOrderDetail(orderId.value)
    startCountdown(detail.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '订单详情加载失败'
  } finally {
    loading.value = false
  }
}

function goOrders() {
  uni.redirectTo({ url: '/pages/order/list' })
}

function goPay() {
  if (!detail.value?.orderNo) {
    return
  }
  uni.navigateTo({ url: `/pages/pay/confirm?orderNo=${encodeURIComponent(detail.value.orderNo)}` })
}

function copyOrderNo() {
  if (!detail.value?.orderNo) {
    return
  }
  uni.setClipboardData({
    data: detail.value.orderNo,
    success: () => uni.showToast({ title: '订单号已复制', icon: 'none' }),
  })
}

function refundStatusText(refundApply: RefundApplySummary) {
  if (refundApply.auditStatus === 1) {
    return '待审核'
  }
  if (refundApply.auditStatus === 3) {
    return '已驳回'
  }
  if (refundApply.refundStatus === 1) {
    return '退款中'
  }
  if (refundApply.refundStatus === 2) {
    return '已退款'
  }
  if (refundApply.refundStatus === 3) {
    return '退款失败'
  }
  return '处理中'
}

function selectRefundReason() {
  if (!detail.value?.refundable || applyingRefund.value) {
    return
  }
  uni.showActionSheet({
    itemList: refundReasonOptions.map((item) => item.label),
    success: async (result) => {
      const selected = refundReasonOptions[result.tapIndex]
      if (!selected) {
        return
      }
      applyingRefund.value = true
      try {
        await applyRefund(orderId.value, selected.code)
        await loadDetail()
        uni.showToast({ title: '退款申请已提交', icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error instanceof ApiError ? error.message : '退款申请失败', icon: 'none' })
      } finally {
        applyingRefund.value = false
      }
    },
  })
}

function confirmClose() {
  if (!detail.value?.closable || closing.value) {
    return
  }
  uni.showModal({
    title: '关闭订单',
    content: '关闭后该订单会变为已关闭，后续不能继续支付。',
    success: async (result) => {
      if (!result.confirm) {
        return
      }
      closing.value = true
      try {
        detail.value = await closeOrder(orderId.value)
        stopCountdown()
        countdownSeconds.value = 0
        uni.showToast({ title: '订单已关闭', icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error instanceof ApiError ? error.message : '关闭订单失败', icon: 'none' })
      } finally {
        closing.value = false
      }
    },
  })
}

function startCountdown(order: OrderDetail) {
  stopCountdown()
  expiredChecking.value = false
  countdownSeconds.value = order.orderStatus === 0 ? Math.max(order.remainingSeconds, 0) : 0
  if (order.orderStatus !== 0) {
    return
  }
  if (countdownSeconds.value <= 0) {
    confirmExpiredOrderStatus()
    return
  }
  countdownTimer = setInterval(() => {
    countdownSeconds.value = Math.max(countdownSeconds.value - 1, 0)
    if (countdownSeconds.value <= 0) {
      stopCountdown()
      confirmExpiredOrderStatus()
    }
  }, 1000)
}

async function confirmExpiredOrderStatus() {
  if (expiredChecking.value || !orderId.value) {
    return
  }
  expiredChecking.value = true
  stopExpiredCheckTimer()
  expiredCheckTimer = setTimeout(async () => {
    try {
      const latest = await getOrderDetail(orderId.value)
      detail.value = latest
      if (latest.orderStatus === 0 && latest.remainingSeconds > 0) {
        startCountdown(latest)
        return
      }
      countdownSeconds.value = 0
    } catch (error) {
      uni.showToast({ title: error instanceof ApiError ? error.message : '订单状态同步失败', icon: 'none' })
    } finally {
      expiredChecking.value = false
      expiredCheckTimer = null
    }
  }, 2000)
}

function stopExpiredCheckTimer() {
  if (!expiredCheckTimer) {
    return
  }
  clearTimeout(expiredCheckTimer)
  expiredCheckTimer = null
}

function stopCountdown() {
  if (!countdownTimer) {
    return
  }
  clearInterval(countdownTimer)
  countdownTimer = null
}
</script>

<style scoped lang="scss">
.order-detail-page {
  min-height: 100vh;
}

.detail-content {
  margin-top: 14rpx;
}

.status-card,
.detail-card {
  padding: 28rpx;
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 52rpx rgba(15, 23, 42, 0.05);
}

.detail-card {
  margin-top: 20rpx;
}

.status-card {
  background:
    radial-gradient(circle at top right, rgba(255, 204, 128, 0.22), transparent 28%),
    linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(255, 248, 237, 0.96));
}

.status-badge {
  display: inline-flex;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 800;
}

.status-badge.pending {
  background: rgba(245, 158, 11, 0.14);
  color: #c2410c;
}

.status-badge.closed {
  background: rgba(100, 116, 139, 0.14);
  color: #475569;
}

.status-badge.paid {
  background: rgba(34, 197, 94, 0.14);
  color: #15803d;
}

.status-badge.refunded {
  background: rgba(14, 116, 144, 0.12);
  color: #0f766e;
}

.status-badge.refund-pending {
  background: rgba(249, 115, 22, 0.14);
  color: #c2410c;
}

.status-badge.refund-processing {
  background: rgba(59, 130, 246, 0.12);
  color: #1d4ed8;
}

.status-badge.refund-rejected,
.status-badge.refund-failed {
  background: rgba(239, 68, 68, 0.12);
  color: #b91c1c;
}

.status-title,
.block-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
}

.status-title {
  margin-top: 20rpx;
}

.status-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  margin-top: 20rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
}

.info-row.emphasis {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 800;
}

.copyable {
  color: #2563eb;
}

.detail-items {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 18rpx;
}

.detail-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  padding: 18rpx;
  border-radius: 22rpx;
  background: #f8fafc;
}

.detail-item-title {
  flex: 1;
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 700;
  line-height: 1.45;
}

.detail-item-price {
  color: #d9480f;
  font-size: 28rpx;
  font-weight: 800;
}

.detail-actions {
  display: flex;
  justify-content: flex-end;
  gap: 14rpx;
  margin-top: 22rpx;
}

.compact-btn {
  width: auto;
  min-width: 168rpx;
  min-height: 72rpx;
  font-size: 24rpx;
  line-height: 72rpx;
}
</style>
