<template>
  <view class="news-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="资讯详情加载中" description="正在打开正文内容。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="资讯详情加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goBack">返回列表</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="detail-card fade-up">
        <WyImage
          v-if="detail.coverUrl"
          class="detail-cover"
          :src="detail.coverUrl"
          fallback="image"
          mode="aspectFill"
          loading-text="封面加载中"
          error-text="封面不可用"
        />
        <view class="detail-title">{{ detail.title }}</view>
        <view class="detail-time">{{ formatTime(detail.publishAt) }}</view>
        <view v-if="detail.summary" class="detail-summary">{{ detail.summary }}</view>
        <rich-text class="detail-content" :nodes="detail.contentHtml" />
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getNewsDetail } from '@/api/interaction'
import StatePanel from '@/components/ui/StatePanel.vue'
import WyImage from '@/components/ui/WyImage.vue'
import type { NewsDetailResponse } from '@/types/api'

const id = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<NewsDetailResponse | null>(null)

onLoad(async (query) => {
  id.value = Number(query?.id || 0)
  if (!id.value) {
    errorMsg.value = '缺少资讯编号。'
    loading.value = false
    return
  }
  await loadDetail()
})

async function loadDetail() {
  if (!id.value) return
  loading.value = true
  errorMsg.value = ''
  try {
    detail.value = await getNewsDetail(id.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '资讯详情加载失败'
  } finally {
    loading.value = false
  }
}

function goBack() {
  uni.navigateBack({
    fail: () => uni.navigateTo({ url: '/pages/news/list' }),
  })
}

function formatTime(value: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '待发布'
}
</script>

<style scoped lang="scss">
.news-detail-page {
  min-height: 100vh;
}

.detail-card {
  padding: 30rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow);
}

.detail-cover {
  width: 100%;
  height: 320rpx;
  margin-bottom: 26rpx;
  border-radius: 26rpx;
}

.detail-title {
  color: var(--wy-ink);
  font-size: 44rpx;
  font-weight: 900;
  line-height: 1.28;
}

.detail-time {
  margin-top: 14rpx;
  color: var(--wy-faint);
  font-size: 24rpx;
}

.detail-summary {
  margin-top: 22rpx;
  padding: 22rpx;
  border-radius: 22rpx;
  background: #f7f8fa;
  color: var(--wy-muted);
  font-size: 27rpx;
  line-height: 1.6;
}

.detail-content {
  display: block;
  margin-top: 28rpx;
  color: var(--wy-ink);
  font-size: 29rpx;
  line-height: 1.8;
}
</style>
