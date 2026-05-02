<template>
  <view class="order-list-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在拉取订单" description="待支付和历史订单正在按状态整理。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="订单列表加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadOrders">重新加载</button>
          <button class="secondary-btn" @tap="goCourseList">去选课</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!orders.length" tone="empty" title="你还没有订单" description="可以先去课程详情加入购物车，或者直接购买一门课程。">
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">去选课</button>
          <button class="secondary-btn" @tap="goCart">查看购物车</button>
        </template>
      </StatePanel>

      <view v-else class="fade-up">
        <scroll-view scroll-x class="filter-scroll" show-scrollbar="false">
          <view class="filter-row">
            <view
              v-for="item in filters"
              :key="item.value"
              class="filter-chip"
              :class="{ active: activeFilter === item.value }"
              @tap="activeFilter = item.value"
            >
              {{ item.label }}
            </view>
          </view>
        </scroll-view>

        <view v-for="section in displaySections" :key="section.key" class="section-block">
          <view class="section-title">{{ section.title }}</view>
          <view class="order-cards">
            <view v-for="item in section.list" :key="item.id" class="order-card" @tap="goDetail(item.id)">
              <view class="order-card-head">
                <view class="order-badge" :class="badgeClass(item)">{{ getOrderDisplayStatusLabel(item.orderStatus, item.refundApply) }}</view>
                <view class="order-amount">{{ formatPriceCent(item.payAmountCent) }}</view>
              </view>
              <view class="order-meta">订单号 {{ item.orderNo }}</view>
              <view class="order-meta">{{ formatDateTime(item.createdAt) }}</view>
              <view v-if="item.orderStatus === 0" class="countdown-row">剩余支付时间 {{ formatRemainingMinutes(item.remainingSeconds) }}</view>
              <view v-if="item.refundApply" class="refund-row">退款进度：{{ refundStatusText(item.refundApply) }}</view>
              <view class="order-items">
                <view v-for="course in item.items" :key="`${item.id}-${course.courseId}`" class="order-course">
                  {{ course.courseTitle }}
                </view>
              </view>
              <view class="order-actions">
                <button class="ghost-btn compact-btn" @tap.stop="goDetail(item.id)">查看详情</button>
                <button
                  v-if="item.orderStatus === 0"
                  class="primary-btn compact-btn"
                  @tap.stop="goPay(item.orderNo)"
                >
                  继续支付
                </button>
                <button
                  v-if="item.closable"
                  class="secondary-btn compact-btn"
                  :disabled="closingOrderId === item.id"
                  @tap.stop="confirmClose(item.id)"
                >
                  {{ closingOrderId === item.id ? '关闭中' : '关闭订单' }}
                </button>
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
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { closeOrder, getOrderList } from '@/api/order'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { OrderSummary } from '@/types/api'
import {
  formatDateTime,
  formatPriceCent,
  getOrderDisplayStatusLabel,
  getOrderDisplayStatusTone,
} from '@/utils/trade'

type FilterKey = 'ALL' | 'PENDING' | 'CLOSED' | 'REFUNDING' | 'REFUNDED' | 'PAID'

const loading = ref(true)
const errorMsg = ref('')
const orders = ref<OrderSummary[]>([])
const activeFilter = ref<FilterKey>('ALL')
const closingOrderId = ref(0)

const filters = [
  { label: '全部', value: 'ALL' as const },
  { label: '待支付', value: 'PENDING' as const },
  { label: '退款中', value: 'REFUNDING' as const },
  { label: '已退款', value: 'REFUNDED' as const },
  { label: '已关闭', value: 'CLOSED' as const },
  { label: '已支付', value: 'PAID' as const },
]

const displaySections = computed(() => {
  if (activeFilter.value === 'ALL') {
    return [
      { key: 'pending', title: '待支付', list: orders.value.filter((item) => item.orderStatus === 0) },
      { key: 'refunding', title: '退款中', list: orders.value.filter((item) => isRefunding(item)) },
      { key: 'refunded', title: '已退款', list: orders.value.filter((item) => isRefunded(item)) },
      { key: 'closed', title: '已关闭', list: orders.value.filter((item) => item.orderStatus === 2) },
      { key: 'paid', title: '已支付', list: orders.value.filter((item) => isPaidOnly(item)) },
    ].filter((section) => section.list.length)
  }
  return [{
    key: activeFilter.value.toLowerCase(),
    title: filters.find((item) => item.value === activeFilter.value)?.label || '订单',
    list: filteredOrders(activeFilter.value),
  }].filter((section) => section.list.length)
})

onShow(() => {
  loadOrders()
})

onPullDownRefresh(async () => {
  await loadOrders()
  uni.stopPullDownRefresh()
})

async function loadOrders() {
  loading.value = true
  errorMsg.value = ''
  try {
    const result = await getOrderList()
    orders.value = result.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '订单列表加载失败'
  } finally {
    loading.value = false
  }
}

function filteredOrders(filter: FilterKey) {
  switch (filter) {
    case 'PENDING':
      return orders.value.filter((item) => item.orderStatus === 0)
    case 'CLOSED':
      return orders.value.filter((item) => item.orderStatus === 2)
    case 'REFUNDING':
      return orders.value.filter((item) => isRefunding(item))
    case 'REFUNDED':
      return orders.value.filter((item) => isRefunded(item))
    case 'PAID':
      return orders.value.filter((item) => isPaidOnly(item))
    default:
      return orders.value
  }
}

function isRefunding(order: OrderSummary) {
  if (!order.refundApply) {
    return false
  }
  return order.refundApply.auditStatus === 1 || order.refundApply.refundStatus === 1
}

function isRefunded(order: OrderSummary) {
  if (order.orderStatus === 3) {
    return true
  }
  return order.refundApply?.refundStatus === 2
}

function isPaidOnly(order: OrderSummary) {
  if (order.orderStatus !== 1) {
    return false
  }
  return !isRefunding(order) && !isRefunded(order)
}

function badgeClass(order: OrderSummary) {
  return getOrderDisplayStatusTone(order.orderStatus, order.refundApply)
}

function refundStatusText(refundApply: OrderSummary['refundApply']) {
  if (!refundApply) {
    return ''
  }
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

function formatRemainingMinutes(seconds: number) {
  if (!seconds || seconds <= 0) {
    return '即将关闭'
  }
  const totalMinutes = Math.ceil(seconds / 60)
  const hour = Math.floor(totalMinutes / 60)
  const minute = totalMinutes % 60
  if (hour > 0) {
    return minute > 0 ? `${hour}小时${minute}分` : `${hour}小时`
  }
  return `${totalMinutes}分`
}

function goDetail(orderId: number) {
  uni.navigateTo({ url: `/pages/order/detail?id=${orderId}` })
}

function goPay(orderNo: string) {
  uni.navigateTo({ url: `/pages/pay/confirm?orderNo=${encodeURIComponent(orderNo)}` })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function goCart() {
  uni.navigateTo({ url: '/pages/cart/index' })
}

function confirmClose(orderId: number) {
  uni.showModal({
    title: '关闭订单',
    content: '关闭后该订单会变为已关闭，后续不能继续支付。',
    success: async (result) => {
      if (!result.confirm) {
        return
      }
      closingOrderId.value = orderId
      try {
        await closeOrder(orderId)
        await loadOrders()
        uni.showToast({ title: '订单已关闭', icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error instanceof ApiError ? error.message : '关闭订单失败', icon: 'none' })
      } finally {
        closingOrderId.value = 0
      }
    },
  })
}
</script>

<style scoped lang="scss">
.order-list-page {
  min-height: 100vh;
}

.filter-scroll {
  margin-top: 14rpx;
  white-space: nowrap;
}

.filter-row {
  display: inline-flex;
  gap: 14rpx;
  padding-bottom: 4rpx;
}

.filter-chip {
  display: inline-flex;
  min-height: 56rpx;
  align-items: center;
  justify-content: center;
  padding: 0 24rpx;
  border-radius: 999rpx;
  background: #eef2f7;
  color: #64748b;
  font-size: 23rpx;
  font-weight: 700;
}

.filter-chip.active {
  background: linear-gradient(135deg, #111827, #374151);
  color: #fff;
}

.section-block {
  margin-top: 26rpx;
}

.section-title {
  color: var(--wy-ink);
  font-size: 32rpx;
  font-weight: 800;
}

.order-cards {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  margin-top: 16rpx;
}

.order-card {
  padding: 24rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 52rpx rgba(15, 23, 42, 0.05);
}

.order-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.order-badge {
  display: inline-flex;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 800;
}

.order-badge.pending {
  background: rgba(245, 158, 11, 0.14);
  color: #c2410c;
}

.order-badge.closed {
  background: rgba(100, 116, 139, 0.14);
  color: #475569;
}

.order-badge.paid {
  background: rgba(34, 197, 94, 0.14);
  color: #15803d;
}

.order-badge.refunded {
  background: rgba(14, 116, 144, 0.12);
  color: #0f766e;
}

.order-badge.refund-pending {
  background: rgba(249, 115, 22, 0.14);
  color: #c2410c;
}

.order-badge.refund-processing {
  background: rgba(59, 130, 246, 0.12);
  color: #1d4ed8;
}

.order-badge.refund-rejected,
.order-badge.refund-failed {
  background: rgba(239, 68, 68, 0.12);
  color: #b91c1c;
}

.order-amount {
  color: #d9480f;
  font-size: 32rpx;
  font-weight: 800;
}

.order-meta {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.countdown-row {
  margin-top: 14rpx;
  color: #c2410c;
  font-size: 23rpx;
  font-weight: 700;
}

.refund-row {
  margin-top: 14rpx;
  color: #0f766e;
  font-size: 23rpx;
  font-weight: 700;
}

.order-items {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 16rpx;
}

.order-course {
  padding: 10rpx 16rpx;
  border-radius: 18rpx;
  background: #f8fafc;
  color: var(--wy-ink);
  font-size: 23rpx;
  line-height: 1.5;
}

.order-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12rpx;
  margin-top: 20rpx;
}

.compact-btn {
  width: auto;
  min-width: 146rpx;
  min-height: 64rpx;
  font-size: 23rpx;
  line-height: 64rpx;
}
</style>
