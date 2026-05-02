<template>
  <view class="confirm-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在确认订单" description="课程价格快照和结算明细正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="确认页加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadPreview">重新加载</button>
          <button class="secondary-btn" @tap="goBack">返回上一页</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="!previewItems.length"
        tone="empty"
        title="没有可提交的课程"
        description="可能是购物车课程已失效，或直接购买的课程已经不再支持下单。"
      >
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">回到选课页</button>
          <button v-if="source === 'cart'" class="secondary-btn" @tap="goCart">返回购物车</button>
        </template>
      </StatePanel>

      <view v-else class="confirm-content fade-up">
        <view class="confirm-hero">
          <view class="confirm-tag">{{ source === 'cart' ? '购物车结算' : '立即购买' }}</view>
          <view class="confirm-title">确认本次下单课程</view>
          <view class="confirm-desc">订单提交后会进入支付台，超时未支付将自动关闭。</view>
          <view class="confirm-env-note">{{ orderEnvironmentTag }} · {{ orderPaymentHint }}</view>
        </view>

        <view class="confirm-card">
          <view class="block-title">课程清单</view>
          <view class="preview-list">
            <view v-for="item in previewItems" :key="item.courseId" class="preview-item">
              <image class="preview-cover" :src="resolveCourseImage(item.coverUrl || '')" mode="aspectFill" />
              <view class="preview-main">
                <view class="preview-title">{{ item.courseTitle }}</view>
                <view class="preview-teacher">{{ item.teacherName || '讲师信息同步中' }}</view>
              </view>
              <view class="preview-price">{{ formatPriceCent(item.priceCent) }}</view>
            </view>
          </view>
        </view>

        <view class="confirm-card">
          <view class="block-title">费用明细</view>
          <view class="summary-row">
            <text>课程总额</text>
            <text>{{ formatPriceCent(totalAmountCent) }}</text>
          </view>
          <view class="summary-row">
            <text>订单数量</text>
            <text>{{ previewItems.length }} 门</text>
          </view>
          <view class="summary-row emphasis">
            <text>应付金额</text>
            <text>{{ formatPriceCent(totalAmountCent) }}</text>
          </view>
        </view>

        <view class="confirm-card tips-card">
          <view class="block-title">下单提示</view>
          <view class="tip-item">订单金额以本页展示的课程快照为准，提交后会写入订单明细。</view>
          <view class="tip-item">{{ orderPaymentHint }}</view>
          <view class="tip-item">如果课程下架，请回到购物车删除无效条目后重新下单。</view>
        </view>
      </view>
    </view>

    <view v-if="previewItems.length" class="confirm-bar">
      <view>
        <view class="confirm-bar-price">{{ formatPriceCent(totalAmountCent) }}</view>
        <view class="confirm-bar-note">{{ source === 'cart' ? `含 ${previewItems.length} 门课程` : '立即生成待支付订单' }}</view>
      </view>
      <button class="buy-btn" :disabled="submitting" @tap="submitOrder">
        {{ submitting ? '提交中' : '提交订单' }}
      </button>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getCourseDetail } from '@/api/course'
import { createOrder, getCartItems } from '@/api/order'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { CartItem } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { formatPriceCent } from '@/utils/trade'

type PreviewItem = {
  cartItemId?: number
  courseId: number
  courseTitle: string
  teacherName: string | null
  coverUrl: string | null
  priceCent: number
}

const source = ref<'cart' | 'direct'>('direct')
const courseId = ref(0)
const cartItemIds = ref<number[]>([])
const loading = ref(true)
const errorMsg = ref('')
const submitting = ref(false)
const previewItems = ref<PreviewItem[]>([])

let orderEnvironmentTag = 'H5 页面'
let orderPaymentHint = '提交订单后会进入支付宝 H5 支付台，请确认课程与金额后继续。'

const totalAmountCent = computed(() => previewItems.value.reduce((sum, item) => sum + item.priceCent, 0))

onLoad(async (query) => {
  source.value = query?.source === 'cart' ? 'cart' : 'direct'
  courseId.value = Number(query?.courseId || 0)
  cartItemIds.value = String(query?.itemIds || '')
    .split(',')
    .map((item) => Number(item))
    .filter((item) => item > 0)
  await loadPreview()
})

async function loadPreview() {
  loading.value = true
  errorMsg.value = ''
  try {
    if (source.value === 'cart') {
      const cart = await getCartItems()
      previewItems.value = cart.list
        .filter((item) => cartItemIds.value.includes(item.id) && item.orderable)
        .map(toPreviewItemFromCart)
      return
    }
    if (!courseId.value) {
      previewItems.value = []
      return
    }
    const detail = await getCourseDetail(courseId.value)
    if (detail.owned || detail.priceCent <= 0) {
      previewItems.value = []
      return
    }
    previewItems.value = [{
      courseId: detail.id,
      courseTitle: detail.title,
      teacherName: detail.teacherName,
      coverUrl: detail.coverUrl,
      priceCent: detail.priceCent,
    }]
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '确认页加载失败'
  } finally {
    loading.value = false
  }
}

async function submitOrder() {
  if (!previewItems.value.length || submitting.value) {
    return
  }
  submitting.value = true
  try {
    const order = source.value === 'cart'
      ? await createOrder({ source: 'cart', itemIds: previewItems.value.map((item) => item.cartItemId as number) })
      : await createOrder({ source: 'direct', courseId: previewItems.value[0].courseId })
    uni.redirectTo({ url: `/pages/pay/confirm?orderNo=${encodeURIComponent(order.orderNo)}` })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '提交订单失败', icon: 'none' })
  } finally {
    submitting.value = false
  }
}

function goBack() {
  uni.navigateBack({
    fail: () => goCourseList(),
  })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function goCart() {
  uni.redirectTo({ url: '/pages/cart/index' })
}

function toPreviewItemFromCart(item: CartItem): PreviewItem {
  return {
    cartItemId: item.id,
    courseId: item.courseId,
    courseTitle: item.courseTitle,
    teacherName: item.teacherName,
    coverUrl: item.coverUrl,
    priceCent: item.priceCent,
  }
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.confirm-page {
  min-height: 100vh;
  padding-bottom: 168rpx;
}

.confirm-content {
  margin-top: 14rpx;
}

.confirm-hero,
.confirm-card {
  padding: 28rpx;
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 52rpx rgba(15, 23, 42, 0.05);
}

.confirm-card {
  margin-top: 20rpx;
}

.confirm-hero {
  background:
    radial-gradient(circle at top right, rgba(255, 179, 71, 0.22), transparent 28%),
    linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(255, 248, 237, 0.96));
}

.confirm-tag {
  display: inline-flex;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(217, 119, 6, 0.12);
  color: #c2410c;
  font-size: 22rpx;
  font-weight: 800;
}

.confirm-title,
.block-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 800;
}

.confirm-title {
  margin-top: 20rpx;
}

.confirm-desc {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.confirm-env-note {
  margin-top: 16rpx;
  padding: 16rpx 18rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.72);
  color: var(--wy-ink);
  font-size: 23rpx;
  line-height: 1.6;
}

.preview-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  margin-top: 20rpx;
}

.preview-item {
  display: grid;
  grid-template-columns: 160rpx minmax(0, 1fr) auto;
  gap: 18rpx;
  align-items: center;
  padding: 18rpx;
  border-radius: 24rpx;
  background: #f8fafc;
}

.preview-cover {
  width: 160rpx;
  height: 112rpx;
  border-radius: 20rpx;
  background: #edf2f7;
}

.preview-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
  line-height: 1.45;
}

.preview-teacher {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.preview-price {
  color: #d9480f;
  font-size: 29rpx;
  font-weight: 800;
}

.summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 20rpx;
  color: var(--wy-muted);
  font-size: 26rpx;
}

.summary-row.emphasis {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 800;
}

.tips-card {
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.98), rgba(244, 248, 255, 0.98));
}

.tip-item {
  margin-top: 18rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.7;
}

.confirm-bar {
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

.confirm-bar-price {
  color: #d9480f;
  font-size: 38rpx;
  font-weight: 800;
}

.confirm-bar-note {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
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
