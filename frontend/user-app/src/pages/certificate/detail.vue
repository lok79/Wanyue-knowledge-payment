<template>
  <view class="certificate-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在生成证书视图" description="课程信息、学员信息和证书编号正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="证书加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goList">返回证书列表</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="fade-up">
        <view class="certificate-stage">
          <view class="certificate-card">
            <view class="certificate-shine" />
            <view class="certificate-border">
              <view class="certificate-topline">YUNZHI CLASSROOM</view>
              <view class="certificate-mark">课程完成证书</view>
              <view class="certificate-course-image-wrap">
                <image class="certificate-course-image" :src="resolveCourseImage(detail.courseCoverUrl)" mode="aspectFill" />
              </view>

              <view class="certificate-label">授予学员</view>
              <view class="certificate-user">{{ detail.userName }}</view>

              <view class="certificate-copy">
                完成课程《{{ detail.courseTitle }}》，达到平台学习要求，特此颁发此证书，以资鼓励。
              </view>

              <view class="certificate-meta-grid">
                <view class="certificate-meta-item">
                  <text class="meta-label">讲师</text>
                  <text class="meta-value">{{ detail.teacherName || '平台讲师' }}</text>
                </view>
                <view class="certificate-meta-item">
                  <text class="meta-label">完成日期</text>
                  <text class="meta-value">{{ formatDate(detail.completedAt) }}</text>
                </view>
              </view>

              <view class="certificate-footer">
                <view>
                  <view class="meta-label">证书编号</view>
                  <view class="certificate-no">{{ detail.certificateNo }}</view>
                </view>
                <view class="certificate-seal">
                  <text>云知</text>
                  <text>课堂</text>
                </view>
              </view>
            </view>
          </view>
        </view>

        <view class="tips-card">
          <view class="tips-title">分享建议</view>
          <view class="tips-copy">长按保存或直接截图，都比较适合发朋友圈、社群或学习打卡记录。</view>
        </view>

        <view class="action-row">
          <button class="secondary-btn compact-btn" @tap="goList">返回列表</button>
          <button class="primary-btn compact-btn" @tap="shareHint">分享给好友</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getCertificate } from '@/api/learn'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { CertificateItem } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'

const loading = ref(true)
const errorMsg = ref('')
const detail = ref<CertificateItem | null>(null)
const certificateId = ref(0)

onLoad((query) => {
  certificateId.value = Number(query?.id || 0)
  loadDetail()
})

async function loadDetail() {
  if (!certificateId.value) {
    errorMsg.value = '缺少证书编号'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    detail.value = await getCertificate(certificateId.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '证书详情加载失败'
  } finally {
    loading.value = false
  }
}

function goList() {
  uni.navigateTo({ url: '/pages/certificate/list' })
}

function shareHint() {
  uni.showToast({
    title: '请使用系统截图或长按保存分享',
    icon: 'none',
    duration: 2200,
  })
}

function formatDate(value: string) {
  if (!value) {
    return '--'
  }
  return value.replace('T', ' ').slice(0, 10)
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.certificate-detail-page {
  min-height: 100vh;
}

.certificate-stage {
  position: relative;
  padding: 18rpx 0 10rpx;
}

.certificate-card {
  position: relative;
  overflow: hidden;
  border-radius: 38rpx;
  background:
    radial-gradient(circle at top left, rgba(255, 255, 255, 0.72), transparent 28%),
    linear-gradient(145deg, #fff4cf 0%, #f6dd9c 30%, #f2c96f 100%);
  box-shadow: 0 28rpx 80rpx rgba(147, 104, 17, 0.18);
}

.certificate-shine {
  position: absolute;
  top: -120rpx;
  right: -80rpx;
  width: 320rpx;
  height: 320rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.28);
  filter: blur(10rpx);
}

.certificate-border {
  position: relative;
  margin: 20rpx;
  padding: 42rpx 34rpx 38rpx;
  border: 2rpx solid rgba(116, 78, 10, 0.22);
  border-radius: 30rpx;
  background:
    linear-gradient(180deg, rgba(255, 251, 240, 0.92), rgba(255, 248, 229, 0.98)),
    #fffaf0;
}

.certificate-topline {
  color: rgba(116, 78, 10, 0.72);
  font-size: 21rpx;
  font-weight: 700;
  letter-spacing: 5rpx;
  text-align: center;
}

.certificate-mark {
  margin-top: 20rpx;
  color: #6d4e18;
  font-size: 48rpx;
  font-weight: 900;
  letter-spacing: 4rpx;
  text-align: center;
}

.certificate-course-image-wrap {
  display: flex;
  justify-content: center;
  margin-top: 28rpx;
}

.certificate-course-image {
  width: 280rpx;
  height: 160rpx;
  border: 8rpx solid rgba(255, 255, 255, 0.72);
  border-radius: 28rpx;
  background: #f4ede0;
  box-shadow: 0 14rpx 34rpx rgba(120, 85, 20, 0.12);
}

.certificate-label {
  margin-top: 30rpx;
  color: #9a7a3c;
  font-size: 24rpx;
  text-align: center;
}

.certificate-user {
  margin-top: 14rpx;
  color: #5f4212;
  font-size: 54rpx;
  font-weight: 900;
  text-align: center;
}

.certificate-copy {
  margin-top: 26rpx;
  color: #6d5430;
  font-size: 27rpx;
  line-height: 1.85;
  text-align: center;
}

.certificate-meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18rpx;
  margin-top: 34rpx;
}

.certificate-meta-item {
  padding: 22rpx 18rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.48);
  text-align: center;
}

.meta-label {
  color: #9a7a3c;
  font-size: 22rpx;
}

.meta-value {
  margin-top: 8rpx;
  color: #5f4212;
  font-size: 27rpx;
  font-weight: 700;
}

.certificate-footer {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 34rpx;
}

.certificate-no {
  margin-top: 8rpx;
  color: #5b3f12;
  font-size: 25rpx;
  font-weight: 800;
}

.certificate-seal {
  display: flex;
  width: 120rpx;
  height: 120rpx;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border: 6rpx solid rgba(176, 43, 28, 0.82);
  border-radius: 50%;
  color: #b02b1c;
  font-size: 24rpx;
  font-weight: 800;
  line-height: 1.2;
  transform: rotate(-12deg);
}

.tips-card {
  margin-top: 24rpx;
  padding: 26rpx 28rpx;
  border: 1rpx solid rgba(17, 24, 39, 0.06);
  border-radius: 26rpx;
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 14rpx 34rpx rgba(15, 23, 42, 0.05);
}

.tips-title {
  color: var(--wy-ink);
  font-size: 29rpx;
  font-weight: 800;
}

.tips-copy {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.7;
}

.action-row {
  display: flex;
  gap: 14rpx;
  margin-top: 24rpx;
}

.compact-btn {
  flex: 1;
  min-height: 86rpx;
  line-height: 86rpx;
}
</style>
