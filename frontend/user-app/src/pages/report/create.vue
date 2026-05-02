<template>
  <view class="report-page">
    <view class="page-shell">
      <PageHero title="投诉举报" :subtitle="heroSubtitle" />

      <StatePanel
        v-if="submitted"
        tone="empty"
        title="举报已提交"
        description="我们已经收到你的投诉举报，处理进展会通过消息中心和举报记录同步。"
      >
        <template #actions>
          <button class="primary-btn" @tap="goReportList">查看举报记录</button>
          <button class="secondary-btn" @tap="goMessage">查看消息中心</button>
        </template>
      </StatePanel>

      <view v-else class="form-card fade-up">
        <view class="field">
          <text class="label">举报对象</text>
          <view class="target-card">
            <view class="target-card__title">{{ targetTitle }}</view>
            <view class="target-card__desc">{{ targetDesc }}</view>
          </view>
        </view>

        <view class="field">
          <text class="label">举报原因</text>
          <picker :range="reasonOptions" range-key="label" :value="reasonIndex" @change="handleReasonChange">
            <view class="picker-field">
              <text>{{ reasonOptions[reasonIndex]?.label || '请选择原因' }}</text>
              <text class="row-arrow">›</text>
            </view>
          </picker>
        </view>

        <view class="field">
          <text class="label">详细说明</text>
          <textarea
            v-model="content"
            class="input report-textarea"
            maxlength="1000"
            placeholder="请说明具体问题，例如虚假宣传、内容缺失、不当言行等。"
          />
          <view class="counter">{{ content.length }}/1000</view>
        </view>

        <OssImageUploader
          v-model="evidenceUrls"
          scene="report-evidence"
          title="证据图片"
          hint="最多 6 张，单张不超过 10MB。"
          empty-title="还没有上传证据图片"
          empty-desc="可上传聊天截图、课程页面截图、宣传图等辅助材料。"
          :max-count="6"
          :disabled="submitting"
          @uploading-change="uploading = $event"
          @error="submitError = $event"
        />

        <view v-if="submitError" class="error-text">{{ submitError }}</view>

        <view class="action-stack">
          <button class="primary-btn" :disabled="submitDisabled" @tap="submitReport">
            {{ submitting ? '提交中' : uploading ? '图片上传中' : '提交举报' }}
          </button>
          <button class="secondary-btn" :disabled="submitting" @tap="goReportList">查看我的举报</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { createReport } from '@/api/interaction'
import OssImageUploader from '@/components/upload/OssImageUploader.vue'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'

type ReportType = 'COURSE' | 'TEACHER'

interface ReasonOption {
  code: string
  label: string
}

const reasonDict: Record<ReportType, ReasonOption[]> = {
  COURSE: [
    { code: 'FALSE_PROMOTION', label: '虚假宣传' },
    { code: 'POOR_QUALITY', label: '内容质量差' },
    { code: 'NO_DELIVERY', label: '课程内容缺失' },
    { code: 'COPYRIGHT_ISSUE', label: '侵权内容' },
    { code: 'OTHER', label: '其他' },
  ],
  TEACHER: [
    { code: 'IMPROPER_BEHAVIOR', label: '不当言行' },
    { code: 'FALSE_IDENTITY', label: '身份信息异常' },
    { code: 'FRAUD_RISK', label: '涉嫌欺诈' },
    { code: 'COPYRIGHT_ISSUE', label: '侵权内容' },
    { code: 'OTHER', label: '其他' },
  ],
}

const reportType = ref<ReportType>('COURSE')
const targetTeacherId = ref(0)
const targetCourseId = ref(0)
const targetTeacherName = ref('')
const targetCourseTitle = ref('')
const content = ref('')
const evidenceUrls = ref<string[]>([])
const reasonIndex = ref(0)
const submitting = ref(false)
const uploading = ref(false)
const submitted = ref(false)
const submitError = ref('')

const reasonOptions = computed(() => reasonDict[reportType.value])
const currentReason = computed(() => reasonOptions.value[reasonIndex.value] || reasonOptions.value[0])
const heroSubtitle = computed(() => reportType.value === 'COURSE'
  ? '针对课程内容、宣传信息或交付情况发起投诉，平台会统一处理。'
  : '针对讲师身份或行为发起举报，平台会在核实后反馈处理结果。')
const targetTitle = computed(() => reportType.value === 'COURSE'
  ? (targetCourseTitle.value || '未识别课程')
  : (targetTeacherName.value || '未识别讲师'))
const targetDesc = computed(() => reportType.value === 'COURSE'
  ? `讲师：${targetTeacherName.value || '未知讲师'}`
  : `举报对象：讲师 ${targetTeacherName.value || '未知讲师'}`)
const submitDisabled = computed(() => {
  return submitting.value || uploading.value || !content.value.trim() || !currentReason.value
})

onLoad((query) => {
  const type = String(query?.type || 'COURSE').toUpperCase()
  reportType.value = type === 'TEACHER' ? 'TEACHER' : 'COURSE'
  targetTeacherId.value = Number(query?.teacherId || 0)
  targetCourseId.value = Number(query?.courseId || 0)
  targetTeacherName.value = decodeURIComponent(String(query?.teacherName || ''))
  targetCourseTitle.value = decodeURIComponent(String(query?.courseTitle || ''))
})

function handleReasonChange(event: { detail?: { value?: number } }) {
  reasonIndex.value = Number(event.detail?.value || 0)
}

async function submitReport() {
  if (submitDisabled.value) {
    submitError.value = content.value.trim() ? '' : '请先填写详细说明'
    return
  }
  submitting.value = true
  submitError.value = ''
  try {
    await createReport({
      reportType: reportType.value,
      targetTeacherId: targetTeacherId.value,
      targetCourseId: targetCourseId.value,
      reasonCode: currentReason.value.code,
      reasonText: currentReason.value.label,
      content: content.value.trim(),
      evidenceUrls: evidenceUrls.value,
    })
    submitted.value = true
    uni.showToast({ title: '举报已提交', icon: 'success' })
  } catch (error) {
    submitError.value = error instanceof ApiError ? error.message : '举报提交失败'
  } finally {
    submitting.value = false
  }
}

function goReportList() {
  uni.navigateTo({ url: '/pages/report/list' })
}

function goMessage() {
  uni.reLaunch({ url: '/pages/message/index' })
}
</script>

<style scoped lang="scss">
.report-page {
  min-height: 100vh;
}

.target-card {
  padding: 22rpx 24rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.92);
}

.target-card__title {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 700;
}

.target-card__desc {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.picker-field {
  display: flex;
  min-height: 92rpx;
  align-items: center;
  justify-content: space-between;
  padding: 0 26rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.92);
  color: var(--wy-ink);
  font-size: 30rpx;
}

.report-textarea {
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
