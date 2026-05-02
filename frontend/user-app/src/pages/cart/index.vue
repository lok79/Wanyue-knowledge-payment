<template>
  <view class="cart-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在同步购物车" description="课程价格、上下架状态和勾选结果正在拉取。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="购物车加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadCart">重新加载</button>
          <button class="secondary-btn" @tap="goCourseList">去选课</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!cart?.list.length" tone="empty" title="购物车还是空的" description="先去课程列表挑几门课，再回来统一结算。">
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">去选课</button>
          <button class="secondary-btn" @tap="goOrders">查看订单</button>
        </template>
      </StatePanel>

      <view v-else class="cart-content fade-up">
        <!-- <view class="cart-tip-card">
          <view class="cart-tip-title">结算前可先勾选本次要下单的课程</view>
          <view class="cart-tip-desc">同一课程已做去重处理。课程下架后会保留在购物车中，但不能继续结算。</view>
        </view> -->

        <view class="cart-list">
          <view
            v-for="item in cart.list"
            :key="item.id"
            class="cart-item"
            :class="{ 'cart-item--disabled': !item.orderable }"
          >
            <button
              class="select-btn"
              :class="{ active: item.selected && item.orderable }"
              :disabled="pendingItemId === item.id"
              @tap="toggleSelected(item)"
            >
              {{ item.selected && item.orderable ? '已选' : '选择' }}
            </button>

            <image class="cart-cover" :src="resolveCourseImage(item.coverUrl || '')" mode="aspectFill" />

            <view class="cart-main">
              <view class="cart-row-top">
                <view class="cart-title">{{ item.courseTitle }}</view>
                <text class="cart-price">{{ formatPriceCent(item.priceCent) }}</text>
              </view>
              <view class="cart-teacher">{{ item.teacherName || '课程讲师待同步' }}</view>
              <view class="cart-status-row">
                <text class="cart-status" :class="{ warn: !item.orderable }">{{ courseStatusText(item) }}</text>
                <button class="ghost-btn compact-btn" :disabled="pendingItemId === item.id" @tap="confirmDelete(item)">删除</button>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>

    <view v-if="cart?.list.length" class="cart-bar">
      <view>
        <view class="cart-bar-price">{{ formatPriceCent(cart.selectedAmountCent) }}</view>
        <view class="cart-bar-note">已选 {{ cart.selectedCount }} 门课程</view>
      </view>
      <view class="cart-bar-actions">
        <button class="batch-delete-btn" :disabled="submitting || batchDeleting" @tap="confirmBatchDelete">
          {{ batchDeleting ? '删除中' : '批量删除' }}
        </button>
        <button class="buy-btn" :disabled="submitting || batchDeleting" @tap="goCheckout">
        {{ submitting ? '处理中' : '去结算' }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { deleteCartItem, deleteCartItems, getCartItems, updateCartItem } from '@/api/order'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { CartItem, CartListResponse } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { formatPriceCent } from '@/utils/trade'

const loading = ref(true)
const errorMsg = ref('')
const cart = ref<CartListResponse | null>(null)
const pendingItemId = ref(0)
const submitting = ref(false)
const batchDeleting = ref(false)

const selectedIds = computed(() => {
  return (cart.value?.list || [])
    .filter((item) => item.selected && item.orderable)
    .map((item) => item.id)
})
const selectedDeleteIds = computed(() => {
  return (cart.value?.list || [])
    .filter((item) => item.selected)
    .map((item) => item.id)
})

onShow(() => {
  loadCart()
})

onPullDownRefresh(async () => {
  await loadCart()
  uni.stopPullDownRefresh()
})

async function loadCart() {
  await syncCart()
}

async function syncCart(options: { silent?: boolean } = {}) {
  if (!options.silent) {
    loading.value = true
  }
  errorMsg.value = ''
  try {
    cart.value = await getCartItems()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '购物车加载失败'
  } finally {
    if (!options.silent) {
      loading.value = false
    }
  }
}

async function toggleSelected(item: CartItem) {
  if (!item.orderable) {
    uni.showToast({ title: '该课程当前不可结算，请先删除或更换课程', icon: 'none' })
    return
  }
  if (pendingItemId.value) {
    return
  }
  pendingItemId.value = item.id
  try {
    const nextSelected = !item.selected
    applyLocalSelection(item.id, nextSelected)
    await updateCartItem(item.id, nextSelected)
  } catch (error) {
    applyLocalSelection(item.id, item.selected)
    uni.showToast({ title: error instanceof ApiError ? error.message : '更新购物车失败', icon: 'none' })
  } finally {
    pendingItemId.value = 0
  }
}

function confirmDelete(item: CartItem) {
  uni.showModal({
    title: '删除课程',
    content: `确认从购物车移除《${item.courseTitle}》吗？`,
    success: async (result) => {
      if (!result.confirm) {
        return
      }
      pendingItemId.value = item.id
      try {
        await deleteCartItem(item.id)
        removeLocalItem(item.id)
        uni.showToast({ title: '已移出购物车', icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error instanceof ApiError ? error.message : '删除失败', icon: 'none' })
      } finally {
        pendingItemId.value = 0
      }
    },
  })
}

function confirmBatchDelete() {
  if (!selectedDeleteIds.value.length) {
    uni.showToast({ title: '请先选择要删除的课程', icon: 'none' })
    return
  }
  uni.showModal({
    title: '批量删除',
    content: `确认从购物车移除已选的 ${selectedDeleteIds.value.length} 门课程吗？`,
    success: async (result) => {
      if (!result.confirm) {
        return
      }
      batchDeleting.value = true
      try {
        const ids = selectedDeleteIds.value
        await deleteCartItems(ids)
        removeLocalItems(ids)
        uni.showToast({ title: '已批量移出购物车', icon: 'none' })
      } catch (error) {
        uni.showToast({ title: error instanceof ApiError ? error.message : '批量删除失败', icon: 'none' })
      } finally {
        batchDeleting.value = false
      }
    },
  })
}

function applyLocalSelection(itemId: number, selected: boolean) {
  if (!cart.value) {
    return
  }
  cart.value = recalculateCart({
    ...cart.value,
    list: cart.value.list.map((entry) => {
      if (entry.id !== itemId) {
        return entry
      }
      return {
        ...entry,
        selected,
      }
    }),
  })
}

function removeLocalItem(itemId: number) {
  if (!cart.value) {
    return
  }
  cart.value = recalculateCart({
    ...cart.value,
    list: cart.value.list.filter((entry) => entry.id !== itemId),
  })
}

function removeLocalItems(itemIds: number[]) {
  if (!cart.value) {
    return
  }
  const idSet = new Set(itemIds)
  cart.value = recalculateCart({
    ...cart.value,
    list: cart.value.list.filter((entry) => !idSet.has(entry.id)),
  })
}

function recalculateCart(nextCart: CartListResponse) {
  const selectedItems = nextCart.list.filter((item) => item.selected && item.orderable)
  return {
    ...nextCart,
    total: nextCart.list.length,
    selectedCount: selectedItems.length,
    selectedAmountCent: selectedItems.reduce((sum, item) => sum + item.priceCent, 0),
  }
}

function goCheckout() {
  if (!selectedIds.value.length) {
    uni.showToast({ title: '请先选择要结算的课程', icon: 'none' })
    return
  }
  submitting.value = true
  uni.navigateTo({
    url: `/pages/order/confirm?source=cart&itemIds=${selectedIds.value.join(',')}`,
    complete: () => {
      submitting.value = false
    },
  })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function goOrders() {
  uni.navigateTo({ url: '/pages/order/list' })
}

function courseStatusText(item: CartItem) {
  if (!item.orderable) {
    return item.courseStatus === 2 ? '课程暂不可购买' : '课程已下架，暂不可结算'
  }
  // return item.selected ? '本次已选中' : '暂未选中'
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.cart-page {
  min-height: 100vh;
  padding-bottom: 168rpx;
}

.cart-content {
  margin-top: 12rpx;
}

.cart-tip-card {
  padding: 28rpx;
  border-radius: 30rpx;
  background:
    radial-gradient(circle at top right, rgba(91, 124, 255, 0.16), transparent 28%),
    linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(244, 247, 255, 0.96));
  box-shadow: 0 18rpx 48rpx rgba(15, 23, 42, 0.06);
}

.cart-tip-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
}

.cart-tip-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.cart-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  margin-top: 22rpx;
}

.cart-item {
  display: grid;
  grid-template-columns: 108rpx 170rpx minmax(0, 1fr);
  gap: 18rpx;
  align-items: center;
  padding: 22rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 54rpx rgba(15, 23, 42, 0.05);
  transition: transform 180ms ease, box-shadow 180ms ease, opacity 180ms ease;
}

.cart-item--disabled {
  opacity: 0.76;
}

.select-btn {
  min-height: 74rpx;
  border-radius: 999rpx;
  background: linear-gradient(180deg, #eef2f7, #e4ebf3);
  color: #64748b;
  font-size: 24rpx;
  line-height: 74rpx;
  transition: transform 160ms ease, background 160ms ease, color 160ms ease, box-shadow 160ms ease;
}

.select-btn.active {
  background: linear-gradient(135deg, #1d4ed8, #2563eb);
  color: #fff;
  box-shadow: 0 12rpx 24rpx rgba(37, 99, 235, 0.24);
}

.cart-cover {
  width: 170rpx;
  height: 124rpx;
  border-radius: 22rpx;
  background: #eef2f7;
}

.cart-main {
  min-width: 0;
}

.cart-row-top {
  display: flex;
  gap: 16rpx;
  align-items: start;
  justify-content: space-between;
}

.cart-title {
  flex: 1;
  color: var(--wy-ink);
  font-size: 29rpx;
  font-weight: 800;
  line-height: 1.45;
}

.cart-price {
  color: #d9480f;
  font-size: 30rpx;
  font-weight: 800;
  white-space: nowrap;
}

.cart-teacher {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.cart-status-row {
  display: flex;
  gap: 16rpx;
  align-items: center;
  justify-content: space-between;
  margin-top: 18rpx;
}

.cart-status {
  color: #2563eb;
  font-size: 23rpx;
  font-weight: 700;
}

.cart-status.warn {
  color: #d9480f;
}

.compact-btn {
  min-width: 124rpx;
  min-height: 62rpx;
  font-size: 22rpx;
  line-height: 62rpx;
}

.cart-bar {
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

.cart-bar-price {
  color: #d9480f;
  font-size: 38rpx;
  font-weight: 800;
}

.cart-bar-note {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.cart-bar-actions {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.batch-delete-btn {
  min-width: 178rpx;
  min-height: 86rpx;
  border-radius: 999rpx;
  border: 1rpx solid rgba(217, 72, 15, 0.18);
  background: rgba(255, 247, 237, 0.96);
  color: #d9480f;
  font-size: 26rpx;
  font-weight: 700;
  line-height: 86rpx;
}

.buy-btn {
  min-width: 220rpx;
  min-height: 92rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #111827, #364152);
  color: #fff;
  font-size: 28rpx;
  line-height: 92rpx;
}
</style>
