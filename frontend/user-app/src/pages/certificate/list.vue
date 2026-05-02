<template>
  <view class="certificate-list-page">
    <view class="page-shell">
      <PageHero title="我的证书" subtitle="完成课程后自动颁发，随时可以回来看，也适合分享给朋友。" />

      <StatePanel v-if="loading" tone="loading" title="正在整理证书" description="课程完成记录和证书编号正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="证书加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadCertificates">重新加载</button>
          <button class="secondary-btn" @tap="goLearn">去学习中心</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!items.length" tone="empty" title="还没有获得证书" description="当一门课程的全部课时达到完成条件后，证书会自动出现在这里。">
        <template #actions>
          <button class="primary-btn" @tap="goLearn">去学习中心</button>
        </template>
      </StatePanel>

      <view v-else class="certificate-list fade-up">
        <view v-for="item in items" :key="item.id" class="certificate-card" @tap="goDetail(item.id)">
          <image class="certificate-cover" :src="resolveCourseImage(item.courseCoverUrl)" mode="aspectFill" />
          <view class="certificate-main">
            <view class="certificate-title">{{ item.courseTitle }}</view>
            <view class="certificate-meta">学员 {{ item.userName }} · {{ item.teacherName || '平台讲师' }}</view>
            <view class="certificate-info">
              <text>完成于 {{ formatDate(item.completedAt) }}</text>
              <text class="certificate-no">{{ item.certificateNo }}</text>
            </view>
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
import { getCertificates } from '@/api/learn'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { CertificateItem } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'

const loading = ref(true)
const errorMsg = ref('')
const items = ref<CertificateItem[]>([])

onShow(loadCertificates)

onPullDownRefresh(async () => {
  await loadCertificates()
  uni.stopPullDownRefresh()
})

async function loadCertificates() {
  loading.value = true
  errorMsg.value = ''
  try {
    const response = await getCertificates()
    items.value = response.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '证书列表加载失败'
  } finally {
    loading.value = false
  }
}

function goDetail(id: number) {
  uni.navigateTo({ url: `/pages/certificate/detail?id=${id}` })
}

function goLearn() {
  uni.navigateTo({ url: '/pages/learn/index' })
}

function formatDate(value: string) {
  return value ? value.replace('T', ' ').slice(0, 10) : '--'
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.certificate-list-page {
  min-height: 100vh;
}

.certificate-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.certificate-card {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 18rpx;
  border: 1rpx solid rgba(184, 134, 11, 0.14);
  border-radius: 30rpx;
  background:
    linear-gradient(135deg, rgba(255, 250, 235, 0.98), rgba(255, 255, 255, 0.94)),
    #ffffff;
  box-shadow: 0 18rpx 48rpx rgba(148, 101, 20, 0.08);
}

.certificate-cover {
  width: 172rpx;
  height: 128rpx;
  flex: none;
  border-radius: 22rpx;
  background: #f4efe1;
}

.certificate-main {
  flex: 1;
  min-width: 0;
}

.certificate-title {
  color: var(--wy-ink);
  font-size: 31rpx;
  font-weight: 800;
  line-height: 1.35;
}

.certificate-meta {
  margin-top: 8rpx;
  color: #8a6a2c;
  font-size: 23rpx;
}

.certificate-info {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
  margin-top: 14rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.certificate-no {
  color: #6b4f1d;
  font-weight: 700;
}
</style>
