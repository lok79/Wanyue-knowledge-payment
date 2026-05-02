<template>
  <view class="favorite-page">
    <view class="page-shell">
      <PageHero title="我的收藏" subtitle="把想学的课程先放在这里，稍后继续比较或购买。" />

      <StatePanel v-if="loading" tone="loading" title="收藏列表加载中" description="正在同步你收藏的课程。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="收藏列表加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadFavorites">重新加载</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!items.length" tone="empty" title="还没有收藏课程" description="在课程详情页点击收藏后，会出现在这里。">
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">去看课程</button>
        </template>
      </StatePanel>

      <view v-else class="favorite-list fade-up">
        <view v-for="item in items" :key="item.id" class="favorite-card" @tap="goDetail(item.courseId)">
          <image class="favorite-cover" :src="resolveCourseImage(item.coverUrl || '')" mode="aspectFill" />
          <view class="favorite-main">
            <view class="favorite-title">{{ item.title }}</view>
            <view class="favorite-meta">{{ item.teacherName }} · {{ formatTime(item.createdAt) }}</view>
            <view class="favorite-price">{{ formatPrice(item.priceCent) }}</view>
          </view>
          <text class="row-arrow">›</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getFavoriteList } from '@/api/interaction'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { FavoriteItem } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { formatPriceCent } from '@/utils/trade'

const loading = ref(true)
const errorMsg = ref('')
const items = ref<FavoriteItem[]>([])

onShow(loadFavorites)

onPullDownRefresh(async () => {
  await loadFavorites()
  uni.stopPullDownRefresh()
})

async function loadFavorites() {
  loading.value = true
  errorMsg.value = ''
  try {
    const data = await getFavoriteList({ page: 1, pageSize: 50 })
    items.value = data.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '收藏列表加载失败'
  } finally {
    loading.value = false
  }
}

function goDetail(courseId: number) {
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId}` })
}

function goCourseList() {
  uni.navigateTo({ url: '/pages/course/list' })
}

function formatPrice(value: number) {
  return formatPriceCent(value)
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '刚刚收藏'
}
</script>

<style scoped lang="scss">
.favorite-page {
  min-height: 100vh;
}

.favorite-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.favorite-card {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 18rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--wy-shadow);
}

.favorite-cover {
  width: 172rpx;
  height: 128rpx;
  flex: none;
  border-radius: 22rpx;
  background: #eef2f7;
}

.favorite-main {
  flex: 1;
  min-width: 0;
}

.favorite-title {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 800;
  line-height: 1.35;
}

.favorite-meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.favorite-price {
  margin-top: 12rpx;
  color: #d9480f;
  font-size: 30rpx;
  font-weight: 800;
}
</style>
