<template>
  <view class="feedback-page">
    <view class="page-shell">
      <PageHero title="意见反馈" subtitle="描述你遇到的问题，必要时上传截图，图片会通过 OSS 直传保存。" />

      <StatePanel v-if="submitted" tone="empty" title="反馈已提交" description="我们已收到你的反馈，处理进展会通过消息中心通知。">
        <template #actions>
          <button class="primary-btn" @tap="goMessage">查看消息</button>
          <button class="secondary-btn" @tap="resetForm">继续反馈</button>
        </template>
      </StatePanel>

      <view v-else class="form-card fade-up">
        <view class="field">
          <text class="label">反馈内容</text>
          <textarea
            v-model="content"
            class="input feedback-textarea"
            maxlength="1000"
            placeholder="请说明课程播放、订单支付、资料展示或其他使用问题。"
          />
          <view class="counter">{{ content.length }}/1000</view>
        </view>

        <OssImageUploader
          v-model="imageUrls"
          scene="feedback-image"
          title="问题截图"
          hint="最多 6 张，单张不超过 10MB。"
          empty-title="还没有上传截图"
          empty-desc="可上传页面截图，帮助我们定位问题。"
          :max-count="6"
          :disabled="submitting"
          @uploading-change="uploading = $event"
          @error="submitError = $event"
        />

        <view v-if="submitError" class="error-text">{{ submitError }}</view>

        <view class="action-stack">
          <button class="primary-btn" :disabled="submitDisabled" @tap="submitFeedback">
            {{ submitting ? '提交中' : uploading ? '图片上传中' : '提交反馈' }}
          </button>
          <button class="secondary-btn" :disabled="submitting" @tap="goMessage">去消息中心</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ApiError } from '@/api/http'
import { createFeedback } from '@/api/interaction'
import OssImageUploader from '@/components/upload/OssImageUploader.vue'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'

const content = ref('')
const imageUrls = ref<string[]>([])
const submitting = ref(false)
const uploading = ref(false)
const submitted = ref(false)
const submitError = ref('')

const submitDisabled = computed(() => submitting.value || uploading.value || !content.value.trim())

async function submitFeedback() {
  if (submitDisabled.value) {
    submitError.value = content.value.trim() ? '' : '请先填写反馈内容'
    return
  }
  submitting.value = true
  submitError.value = ''
  try {
    await createFeedback({
      content: content.value.trim(),
      imageUrls: imageUrls.value,
    })
    submitted.value = true
    uni.showToast({ title: '提交成功', icon: 'success' })
  } catch (error) {
    submitError.value = error instanceof ApiError ? error.message : '反馈提交失败'
  } finally {
    submitting.value = false
  }
}

function resetForm() {
  content.value = ''
  imageUrls.value = []
  submitError.value = ''
  submitted.value = false
}

function goMessage() {
  uni.reLaunch({ url: '/pages/message/index' })
}
</script>

<style scoped lang="scss">
.feedback-page {
  min-height: 100vh;
}

.feedback-textarea {
  min-height: 240rpx;
  padding: 22rpx 24rpx;
  line-height: 1.6;
  text-align: left;
}

.counter {
  margin-top: 10rpx;
  color: var(--wy-faint);
  font-size: 22rpx;
  text-align: right;
}
</style>
