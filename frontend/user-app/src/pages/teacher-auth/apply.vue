<template>
  <view class="page-shell">
    <PageHero title="讲师认证申请" subtitle="提交真实姓名、教学介绍和资质材料。审核通过后即可开通教师端权限。" />

    <view v-if="pageState === 'loading'" class="loading-card fade-up">
      <view class="status-title">正在读取认证信息</view>
      <view class="status-desc">请稍候，正在确认你当前的讲师认证状态。</view>
    </view>

    <view v-else-if="pageState === 'error'" class="error-card fade-up">
      <view class="status-title">页面加载失败</view>
      <view class="status-desc">{{ pageError }}</view>
      <view class="action-stack">
        <button class="secondary-btn" @tap="loadPage">重新加载</button>
      </view>
    </view>

    <view v-else-if="pageState === 'empty'" class="empty-card fade-up">
      <view class="status-title">当前无法提交申请</view>
      <view class="status-desc">请先登录，再提交讲师认证资料。</view>
      <view class="action-stack">
        <button class="primary-btn" @tap="goLogin">去登录</button>
      </view>
    </view>

    <view v-else class="fade-up">
      <view v-if="isBlocked" class="state-card">
        <view class="state-title">{{ blockTitle }}</view>
        <view class="state-desc">{{ blockDesc }}</view>
        <view class="action-stack">
          <button class="primary-btn" @tap="goStatusPage">查看认证状态</button>
        </view>
      </view>

      <view v-else class="form-card">
        <view class="field">
          <text class="label">真实姓名</text>
          <input v-model.trim="form.realName" class="input" maxlength="64" placeholder="与证件姓名保持一致" />
        </view>

        <view class="field">
          <text class="label">讲师简介</text>
          <textarea
            v-model.trim="form.intro"
            class="intro-textarea"
            maxlength="1000"
            placeholder="例如：10 年教学经验，擅长直播授课和训练营陪跑。"
          />
          <view class="helper-row">{{ form.intro.length }}/1000</view>
        </view>

        <OssImageUploader
          v-model="form.certFiles"
          scene="teacher-auth"
          title="认证材料"
          hint="上传后将保存 OSS 地址，最多 9 张，单张不超过 10MB。"
          empty-title="还没有上传认证材料"
          empty-desc="至少上传 1 张材料图，建议包含教师资格、职业证明或代表性证书。"
          :max-count="9"
          :max-size-mb="10"
          :disabled="submitting"
          @uploading-change="uploading = $event"
          @error="submitError = $event"
        />

        <view v-if="submitError" class="error-text">{{ submitError }}</view>
        <view class="action-stack">
          <button class="primary-btn" :disabled="submitting || uploading" @tap="submit">
            {{ submitting ? '提交中' : uploading ? '材料上传中' : '提交认证申请' }}
          </button>
          <button class="ghost-btn" :disabled="submitting || uploading" @tap="goStatusPage">查看当前状态</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { applyTeacherAuth, getTeacherAuthStatus } from '@/api/user'
import OssImageUploader from '@/components/upload/OssImageUploader.vue'
import PageHero from '@/components/ui/PageHero.vue'
import { useAuthStore } from '@/stores/auth'
import type { TeacherAuthStatus } from '@/types/api'
import { requireRealName, requireTeacherIntro } from '@/utils/validators'

const authStore = useAuthStore()
const pageState = ref<'loading' | 'error' | 'empty' | 'normal'>('loading')
const pageError = ref('')
const submitError = ref('')
const submitting = ref(false)
const uploading = ref(false)
const statusInfo = ref<TeacherAuthStatus | null>(null)
const form = reactive({
  realName: '',
  intro: '',
  certFiles: [] as string[],
})

const isBlocked = computed(() => statusInfo.value?.status === 1 || statusInfo.value?.status === 2)
const blockTitle = computed(() => statusInfo.value?.status === 2 ? '认证已通过' : '认证审核中')
const blockDesc = computed(() => {
  if (statusInfo.value?.status === 2) {
    return '你的讲师认证已经通过，可以直接查看状态页和教师端访问校验结果。'
  }
  return '你已经提交过讲师认证资料，审核完成前不可重复提交。'
})

onShow(() => {
  loadPage()
})

async function loadPage() {
  if (!authStore.isLoggedIn) {
    pageState.value = 'empty'
    return
  }
  pageState.value = 'loading'
  pageError.value = ''
  try {
    const status = await getTeacherAuthStatus()
    statusInfo.value = status
    fillForm(status)
    pageState.value = 'normal'
  } catch (error) {
    pageError.value = error instanceof ApiError ? error.message : '认证信息读取失败'
    pageState.value = 'error'
  }
}

function fillForm(status: TeacherAuthStatus) {
  form.realName = status.realName || ''
  form.intro = status.intro || ''
  form.certFiles = [...status.certFiles]
  submitError.value = ''
}

async function submit() {
  if (uploading.value) {
    submitError.value = '认证材料正在上传，请稍候'
    return
  }
  submitError.value = requireRealName(form.realName)
  if (!submitError.value) {
    submitError.value = requireTeacherIntro(form.intro)
  }
  if (!submitError.value && !form.certFiles.length) {
    submitError.value = '请至少上传 1 张认证材料'
  }
  if (submitError.value) {
    return
  }
  submitting.value = true
  try {
    const status = await applyTeacherAuth({
      realName: form.realName,
      intro: form.intro,
      certFiles: form.certFiles,
    })
    statusInfo.value = status
    if (authStore.profile) {
      authStore.applyProfile({
        ...authStore.profile,
        teacherAuthStatus: 1,
      })
    }
    uni.showToast({ title: '提交成功', icon: 'success' })
    setTimeout(() => {
      uni.redirectTo({ url: '/pages/teacher-auth/status' })
    }, 260)
  } catch (error) {
    submitError.value = error instanceof ApiError ? error.message : '提交失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

function goLogin() {
  uni.redirectTo({ url: '/pages/login/index' })
}

function goStatusPage() {
  uni.navigateTo({ url: '/pages/teacher-auth/status' })
}
</script>

<style scoped lang="scss">
.intro-textarea {
  width: 100%;
  min-height: 220rpx;
  padding: 24rpx 26rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.92);
  color: var(--wy-ink);
  font-size: 29rpx;
  line-height: 1.6;
}

.helper-row {
  margin-top: 12rpx;
  color: var(--wy-faint);
  font-size: 22rpx;
  text-align: right;
}
</style>
