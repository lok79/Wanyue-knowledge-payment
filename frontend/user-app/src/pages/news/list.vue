<template>
  <view class="news-page">
    <view class="page-shell">
      <PageHero title="资讯" subtitle="平台公告、课程动态和学习服务更新会集中发布在这里。" />

      <view class="search-card">
        <input v-model="keyword" class="input" placeholder="搜索资讯标题或摘要" confirm-type="search" @confirm="loadNews" />
        <button class="secondary-btn search-btn" :disabled="loading" @tap="loadNews">搜索</button>
      </view>

      <StatePanel v-if="loading" tone="loading" title="资讯加载中" description="正在拉取最新发布内容。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="资讯加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadNews">重新加载</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!items.length" tone="empty" title="暂无资讯" description="当前没有已发布资讯，可稍后再来查看。" />

      <view v-else class="news-list fade-up">
        <view v-for="item in items" :key="item.id" class="news-card" @tap="goDetail(item.id)">
          <WyImage
            v-if="item.coverUrl"
            class="news-cover"
            :src="item.coverUrl"
            fallback="image"
            mode="aspectFill"
            loading-text="封面加载中"
            error-text="封面不可用"
          />
          <view class="news-main">
            <view class="news-title">{{ item.title }}</view>
            <view class="news-summary">{{ item.summary || '点击查看完整资讯内容。' }}</view>
            <view class="news-time">{{ formatTime(item.publishAt) }}</view>
          </view>
          <text class="row-arrow">›</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getNewsList } from '@/api/interaction'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import WyImage from '@/components/ui/WyImage.vue'
import type { NewsItem } from '@/types/api'

const loading = ref(true)
const errorMsg = ref('')
const keyword = ref('')
const items = ref<NewsItem[]>([])

loadNews()

onPullDownRefresh(async () => {
  await loadNews()
  uni.stopPullDownRefresh()
})

async function loadNews() {
  loading.value = true
  errorMsg.value = ''
  try {
    const data = await getNewsList({ keyword: keyword.value, page: 1, pageSize: 30 })
    items.value = data.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '资讯加载失败'
  } finally {
    loading.value = false
  }
}

function goDetail(id: number) {
  uni.navigateTo({ url: `/pages/news/detail?id=${id}` })
}

function formatTime(value: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '待发布'
}
</script>

<style scoped lang="scss">
.news-page {
  min-height: 100vh;
}

.search-card {
  display: flex;
  gap: 14rpx;
  align-items: center;
  margin-bottom: 24rpx;
}

.search-btn {
  width: 168rpx;
  flex: none;
}

.news-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.news-card {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 22rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow);
}

.news-cover {
  width: 150rpx;
  height: 118rpx;
  flex: none;
  border-radius: 20rpx;
}

.news-main {
  flex: 1;
  min-width: 0;
}

.news-title {
  color: var(--wy-ink);
  font-size: 31rpx;
  font-weight: 800;
  line-height: 1.35;
}

.news-summary {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.5;
}

.news-time {
  margin-top: 10rpx;
  color: var(--wy-faint);
  font-size: 22rpx;
}
</style>
