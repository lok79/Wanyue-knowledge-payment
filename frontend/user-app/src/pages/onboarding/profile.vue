<template>
  <view class="onboarding-page">
    <view class="onboarding-top">
      <text class="top-back" @tap="handleBack">←</text>
      <view class="top-progress">
        <view
          v-for="item in stepCount"
          :key="item"
          class="top-progress-item"
          :class="{ 'top-progress-item--active': item <= currentStep }"
        />
      </view>
      <text class="top-skip" @tap="skipOnboarding">{{ submitting ? '' : '跳过' }}</text>
    </view>

    <view v-if="loading" class="state-wrap">
      <view class="state-title">正在读取你的资料</view>
      <view class="state-desc">请稍候，我们马上开始。</view>
    </view>

    <view v-else-if="loadError" class="state-wrap state-wrap--error">
      <view class="state-title">资料加载失败</view>
      <view class="state-desc">{{ loadError }}</view>
      <button class="primary-btn" @tap="loadProfile">重新加载</button>
    </view>

    <scroll-view v-else scroll-y class="onboarding-scroll">
      <view class="onboarding-content">
        <template v-if="currentStep === 1">
          <view class="page-title">你的基本信息</view>

          <view class="soul-card">
            <view class="field-label">🙂 昵称</view>
            <view class="nickname-row">
              <input
                v-model.trim="form.nickname"
                class="nickname-input"
                maxlength="64"
                placeholder="请输入昵称"
                placeholder-class="field-placeholder"
              />
              <text class="random-icon" @tap="randomizeNickname">⟳</text>
            </view>
          </view>

          <view class="soul-card soul-card--birth">
            <view class="field-label">📅 出生日期</view>
            <view class="birth-picker-wrap">
              <view class="birth-picker__mask birth-picker__mask--top" />
              <view class="birth-picker__mask birth-picker__mask--bottom" />
              <view class="birth-picker__focus-bar" />
              <picker-view
                class="birth-picker"
                :value="[birthYearIndex, birthMonthIndex, birthDayIndex]"
                indicator-style="height: 74rpx;background:transparent;"
                @change="handleBirthPickerChange"
              >
                <picker-view-column>
                  <view
                    v-for="(year, index) in yearOptions"
                    :key="year"
                    class="birth-picker__item"
                    :class="{ 'birth-picker__item--active': index === birthYearIndex }"
                  >
                    {{ year }} 年
                  </view>
                </picker-view-column>
                <picker-view-column>
                  <view
                    v-for="(month, index) in monthOptions"
                    :key="month"
                    class="birth-picker__item"
                    :class="{ 'birth-picker__item--active': index === birthMonthIndex }"
                  >
                    {{ month }} 月
                  </view>
                </picker-view-column>
                <picker-view-column>
                  <view
                    v-for="(day, index) in birthDayOptions"
                    :key="day"
                    class="birth-picker__item"
                    :class="{ 'birth-picker__item--active': index === birthDayIndex }"
                  >
                    {{ day }} 日
                  </view>
                </picker-view-column>
              </picker-view>
            </view>
          </view>

          <view class="gender-row">
            <view
              class="gender-btn"
              :class="{ 'gender-btn--active': form.gender === 1 }"
              @tap="form.gender = 1"
            >
              男
            </view>
            <view
              class="gender-btn"
              :class="{ 'gender-btn--active': form.gender === 2 }"
              @tap="form.gender = 2"
            >
              女
            </view>
          </view>

          <view v-if="stepError" class="error-text">{{ stepError }}</view>
          <button class="next-btn" :disabled="submitting" @tap="goStep2">下一步</button>
        </template>

        <template v-else-if="currentStep === 2">
          <view class="page-title">选标签，遇见同频连接</view>
          <view class="page-subtitle">把你的学习状态和兴趣告诉大家</view>

          <view class="tag-section">
            <view class="tag-title">🌟 当前身份（至少选1个）</view>
            <view class="tag-list">
              <view
                v-for="tag in ONBOARDING_IDENTITY_TAGS"
                :key="tag"
                class="tag-chip"
                :class="{ 'tag-chip--active': selectedIdentityTags.includes(tag) }"
                @tap="toggleTag('identity', tag)"
              >
                {{ tag }}
              </view>
            </view>
          </view>

          <view class="tag-section">
            <view class="tag-title">🎯 学习目标（至少选1个）</view>
            <view class="tag-list">
              <view
                v-for="tag in ONBOARDING_GOAL_TAGS"
                :key="tag"
                class="tag-chip"
                :class="{ 'tag-chip--active': selectedGoalTags.includes(tag) }"
                @tap="toggleTag('goal', tag)"
              >
                {{ tag }}
              </view>
            </view>
          </view>

          <view class="tag-section">
            <view class="tag-title">🎨 学习风格（至少选1个）</view>
            <view class="tag-list">
              <view
                v-for="tag in ONBOARDING_STYLE_TAGS"
                :key="tag"
                class="tag-chip"
                :class="{ 'tag-chip--active': selectedStyleTags.includes(tag) }"
                @tap="toggleTag('style', tag)"
              >
                {{ tag }}
              </view>
            </view>
          </view>

          <view class="tag-section">
            <view class="tag-title">📚 偏好内容（可选）</view>
            <view class="tag-list">
              <view
                v-for="tag in ONBOARDING_CONTENT_TAGS"
                :key="tag"
                class="tag-chip"
                :class="{ 'tag-chip--active': selectedContentTags.includes(tag) }"
                @tap="toggleTag('content', tag)"
              >
                {{ tag }}
              </view>
            </view>
          </view>

          <view v-if="stepError" class="error-text">{{ stepError }}</view>
          <button class="next-btn" :disabled="submitting" @tap="goStep3">下一步</button>
        </template>

        <template v-else>
          <view class="page-title">定义你的学习形象</view>
          <view class="page-subtitle">最后一步，选择你喜欢的头像</view>

          <view class="avatar-stage">
            <view class="avatar-preview-ring">
              <image v-if="form.avatar" class="avatar-preview" :src="avatarPreviewUrl" mode="aspectFill" />
              <view v-else class="avatar-preview avatar-preview--empty">+</view>
            </view>
            <view class="avatar-method-row">
              <button class="method-btn" :disabled="avatarUploading || submitting" @tap="pickAvatarImage">
                {{ avatarUploading ? `上传中 ${avatarUploadProgress}%` : '从相册选择' }}
              </button>
              <button
                class="method-btn"
                :disabled="avatarUploading || submitting || aiAvatarLoading || aiPromptPreviewLoading || !aiAvatarEnabled"
                @tap="tryGenerateAiAvatar"
              >
                {{ aiPromptPreviewLoading ? '分析中' : aiAvatarLoading ? '生成中' : 'AI 生成' }}
              </button>
            </view>
            <view class="ai-policy-tip">{{ aiAvatarPolicyText }}</view>
            <view class="avatar-swiper-title">快速选择默认头像</view>
            <scroll-view scroll-x class="avatar-swiper">
              <view class="avatar-swiper-track">
                <view
                  v-for="item in defaultAvatarOptions"
                  :key="item"
                  class="avatar-thumb-wrap"
                  :class="{ 'avatar-thumb-wrap--active': form.avatar === item }"
                  @tap="selectDefaultAvatar(item)"
                >
                  <image class="avatar-thumb" :src="item" mode="aspectFill" />
                </view>
              </view>
            </scroll-view>
          </view>

          <view v-if="stepError" class="error-text">{{ stepError }}</view>
          <button class="next-btn next-btn--strong" :disabled="submitting || avatarUploading" @tap="finishOnboarding">
            {{ submitting ? '保存中...' : '开始体验' }}
          </button>
        </template>
      </view>
    </scroll-view>

    <view v-if="aiPromptPreviewVisible" class="prompt-preview-mask" @tap="closeAiPromptPreview">
      <view class="prompt-preview-sheet" @tap.stop>
        <view class="prompt-preview-title">发送前提示词预览</view>
        <view class="prompt-preview-subtitle">确认后才会发送到腾讯混元</view>
        <scroll-view scroll-y class="prompt-preview-scroll">
          <view class="prompt-preview-item"><text class="prompt-preview-label">基础风格：</text>{{ aiPromptPreview?.style || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">性别：</text>{{ aiPromptPreview?.genderHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">年龄：</text>{{ aiPromptPreview?.ageHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">年龄风格：</text>{{ aiPromptPreview?.ageStyleHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">性格推断：</text>{{ aiPromptPreview?.personalityHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">视觉风格：</text>{{ aiPromptPreview?.visualStyleHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">氛围：</text>{{ aiPromptPreview?.moodHint || '-' }}</view>
          <view class="prompt-preview-item"><text class="prompt-preview-label">兴趣元素：</text>{{ aiPromptPreview?.hobbyHint || '-' }}</view>
          <view class="prompt-preview-item prompt-preview-item--full">
            <view class="prompt-preview-label">完整提示词：</view>
            <view class="prompt-preview-full">{{ aiPromptPreview?.prompt || '-' }}</view>
          </view>
        </scroll-view>
        <view class="prompt-preview-actions">
          <button class="prompt-cancel-btn" :disabled="aiAvatarLoading" @tap="closeAiPromptPreview">取消</button>
          <button class="prompt-confirm-btn" :disabled="aiAvatarLoading" @tap="confirmGenerateAiAvatar">
            {{ aiAvatarLoading ? '生成中...' : '确认发送到混元' }}
          </button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { generateAiAvatar, getAiAvatarPolicy, previewAiAvatarPrompt, updateProfile } from '@/api/user'
import {
  ONBOARDING_CONTENT_TAGS,
  ONBOARDING_GOAL_TAGS,
  ONBOARDING_IDENTITY_TAGS,
  ONBOARDING_STYLE_TAGS,
  PROFILE_TAG_MAX_CUSTOM,
  PROFILE_TAG_MAX_SELECTED,
  normalizeProfileTagList,
} from '@/constants/profile-tags'
import { useAuthStore } from '@/stores/auth'
import { normalizeOnboardingRedirect } from '@/utils/onboarding'
import { uploadImageToOss } from '@/utils/oss-upload'
import { resolveImageUrl } from '@/utils/media'
import type { AiAvatarGeneratePayload, AiAvatarPolicy, AiAvatarPromptPreview } from '@/types/api'

interface LocalAvatarFile {
  path: string
  size?: number
  name?: string
}

const authStore = useAuthStore()
const stepCount = 3
const currentStep = ref(1)
const loading = ref(false)
const loadError = ref('')
const stepError = ref('')
const submitting = ref(false)
const avatarUploading = ref(false)
const avatarUploadProgress = ref(0)
const aiAvatarLoading = ref(false)
const aiPromptPreviewLoading = ref(false)
const aiPromptPreviewVisible = ref(false)
const aiAvatarPolicy = ref<AiAvatarPolicy | null>(null)
const aiPromptPreview = ref<AiAvatarPromptPreview | null>(null)
const pendingAiPayload = ref<AiAvatarGeneratePayload | null>(null)
const redirectUrl = ref('')
const yearMin = 1960
const yearMax = new Date().getFullYear()

const form = reactive({
  nickname: '',
  avatar: '',
  gender: 0,
  province: '',
  city: '',
  district: '',
  addressDetail: '',
  customTags: [] as string[],
  profileTags: [] as string[],
})

const birthYearIndex = ref(yearMax - 2000)
const birthMonthIndex = ref(0)
const birthDayIndex = ref(0)

const selectedIdentityTags = ref<string[]>([])
const selectedGoalTags = ref<string[]>([])
const selectedStyleTags = ref<string[]>([])
const selectedContentTags = ref<string[]>([])

const yearOptions = computed(() => Array.from({ length: yearMax - yearMin + 1 }, (_, index) => yearMin + index))
const monthOptions = computed(() => Array.from({ length: 12 }, (_, index) => index + 1))
const birthDayOptions = computed(() => {
  const year = yearOptions.value[birthYearIndex.value] || 2000
  const month = monthOptions.value[birthMonthIndex.value] || 1
  const maxDay = new Date(year, month, 0).getDate()
  return Array.from({ length: maxDay }, (_, index) => index + 1)
})

const defaultAvatarOptions = [
  '/static/placeholders/avatar-default-1.svg',
  '/static/placeholders/avatar-default-2.svg',
  '/static/placeholders/avatar-default-3.svg',
  '/static/placeholders/avatar-default-4.svg',
]

const nicknamePool = [
  '晨光学习者',
  '卷卷同学',
  '晚风读书人',
  '向上生长',
  '今日也进步',
  '小目标达成者',
]

const avatarPreviewUrl = computed(() => resolveImageUrl(form.avatar, 'avatar'))
const aiAvatarEnabled = computed(() => aiAvatarPolicy.value?.enabled !== false)
const aiAvatarPolicyText = computed(() => {
  const policy = aiAvatarPolicy.value
  if (!policy) {
    return 'AI 头像：默认每日免费 1 次，正在读取额度...'
  }
  if (!policy.enabled) {
    return 'AI 头像：当前已关闭，可先使用默认头像或相册上传'
  }
  if (policy.unlimited) {
    return 'AI 头像：当前不限次数，可反复生成和替换'
  }
  if (policy.todayFreeRemaining > 0) {
    return `AI 头像：今日还可免费 ${policy.todayFreeRemaining} 次`
  }
  if (policy.allowPaid) {
    return `AI 头像：免费次数已用完，继续生成每次消耗 ${policy.priceCredit} 积分（当前 ${policy.creditBalance}）`
  }
  return 'AI 头像：今日免费次数已用完，请明天再来'
})

const birthDateValue = computed(() => {
  const year = yearOptions.value[birthYearIndex.value]
  const month = monthOptions.value[birthMonthIndex.value]
  const day = birthDayOptions.value[birthDayIndex.value]
  if (!year || !month || !day) {
    return ''
  }
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
})

onLoad((query) => {
  redirectUrl.value = normalizeOnboardingRedirect(typeof query?.redirect === 'string' ? query.redirect : '')
})

onShow(() => {
  loadProfile()
})

async function loadProfile() {
  if (!authStore.isLoggedIn) {
    uni.redirectTo({ url: '/pages/login/index' })
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const profile = await authStore.refreshProfile()
    if (!profile) {
      loadError.value = '请先登录后继续'
      return
    }
    fillForm()
    await loadAiAvatarPolicy()
  } catch (error) {
    loadError.value = error instanceof ApiError ? error.message : '资料读取失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function loadAiAvatarPolicy() {
  try {
    aiAvatarPolicy.value = await getAiAvatarPolicy()
  } catch {
    aiAvatarPolicy.value = null
  }
}

function fillForm() {
  const profile = authStore.profile
  if (!profile) {
    return
  }
  form.nickname = profile.nickname || ''
  form.avatar = profile.avatar || ''
  form.gender = profile.gender || 0
  form.province = profile.province || ''
  form.city = profile.city || ''
  form.district = profile.district || ''
  form.addressDetail = profile.addressDetail || ''
  form.customTags = normalizeProfileTagList(profile.customTags || [], PROFILE_TAG_MAX_CUSTOM)
  form.profileTags = normalizeProfileTagList(profile.profileTags || [], PROFILE_TAG_MAX_SELECTED)
  selectedIdentityTags.value = form.profileTags.filter((tag) => ONBOARDING_IDENTITY_TAGS.includes(tag as (typeof ONBOARDING_IDENTITY_TAGS)[number]))
  selectedGoalTags.value = form.profileTags.filter((tag) => ONBOARDING_GOAL_TAGS.includes(tag as (typeof ONBOARDING_GOAL_TAGS)[number]))
  selectedStyleTags.value = form.profileTags.filter((tag) => ONBOARDING_STYLE_TAGS.includes(tag as (typeof ONBOARDING_STYLE_TAGS)[number]))
  selectedContentTags.value = form.profileTags.filter((tag) => ONBOARDING_CONTENT_TAGS.includes(tag as (typeof ONBOARDING_CONTENT_TAGS)[number]))
  applyBirthDateToPicker(profile.birthDate)
}

function applyBirthDateToPicker(source: string | null | undefined) {
  const value = (source || '').trim()
  const matched = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value)
  if (!matched) {
    return
  }
  const year = Number(matched[1])
  const month = Number(matched[2])
  const day = Number(matched[3])
  const yIndex = yearOptions.value.indexOf(year)
  if (yIndex >= 0) {
    birthYearIndex.value = yIndex
  }
  if (month >= 1 && month <= 12) {
    birthMonthIndex.value = month - 1
  }
  const maxDay = new Date(year, month, 0).getDate()
  if (day >= 1 && day <= maxDay) {
    birthDayIndex.value = day - 1
  } else {
    birthDayIndex.value = 0
  }
}

function handleBirthPickerChange(event: { detail?: { value?: number[] } }) {
  const values = event.detail?.value || []
  const yearIdx = Number(values[0] || 0)
  const monthIdx = Number(values[1] || 0)
  const dayIdx = Number(values[2] || 0)
  birthYearIndex.value = clamp(yearIdx, 0, Math.max(yearOptions.value.length - 1, 0))
  birthMonthIndex.value = clamp(monthIdx, 0, 11)
  const maxDayIndex = Math.max(birthDayOptions.value.length - 1, 0)
  birthDayIndex.value = clamp(dayIdx, 0, maxDayIndex)
}

function clamp(value: number, min: number, max: number) {
  return Math.min(Math.max(value, min), max)
}

function randomizeNickname() {
  const random = nicknamePool[Math.floor(Math.random() * nicknamePool.length)]
  form.nickname = random
}

function toggleTag(group: 'identity' | 'goal' | 'style' | 'content', tag: string) {
  const target = group === 'identity'
    ? selectedIdentityTags
    : group === 'goal'
      ? selectedGoalTags
      : group === 'style'
        ? selectedStyleTags
        : selectedContentTags
  if (target.value.includes(tag)) {
    target.value = target.value.filter((item) => item !== tag)
    return
  }
  target.value = [...target.value, tag]
}

function goStep2() {
  stepError.value = ''
  if (!form.nickname.trim()) {
    stepError.value = '请先填写昵称'
    return
  }
  if (!birthDateValue.value) {
    stepError.value = '请选择出生日期'
    return
  }
  if (form.gender !== 1 && form.gender !== 2) {
    stepError.value = '请选择性别'
    return
  }
  currentStep.value = 2
}

function goStep3() {
  stepError.value = ''
  if (!selectedIdentityTags.value.length || !selectedGoalTags.value.length || !selectedStyleTags.value.length) {
    stepError.value = '身份、目标、风格每项至少选择 1 个'
    return
  }
  const onboardingTagSet = new Set([
    ...ONBOARDING_IDENTITY_TAGS,
    ...ONBOARDING_GOAL_TAGS,
    ...ONBOARDING_STYLE_TAGS,
    ...ONBOARDING_CONTENT_TAGS,
  ])
  const preserved = form.profileTags.filter((tag) => !onboardingTagSet.has(tag as never))
  form.profileTags = normalizeProfileTagList([
    ...preserved,
    ...selectedIdentityTags.value,
    ...selectedGoalTags.value,
    ...selectedStyleTags.value,
    ...selectedContentTags.value,
  ], PROFILE_TAG_MAX_SELECTED)
  currentStep.value = 3
}

function handleBack() {
  stepError.value = ''
  if (currentStep.value > 1) {
    currentStep.value -= 1
    return
  }
  const backPages = getCurrentPages()
  if (backPages.length > 1) {
    uni.navigateBack()
    return
  }
  uni.reLaunch({ url: '/pages/login/index' })
}

async function skipOnboarding() {
  if (submitting.value || avatarUploading.value) {
    return
  }
  stepError.value = ''
  const profile = authStore.profile
  if (!profile) {
    stepError.value = '资料读取失败，请重新登录后重试'
    return
  }
  submitting.value = true
  try {
    const nextProfile = await updateProfile({
      nickname: profile.nickname || `用户${Date.now().toString().slice(-4)}`,
      avatar: profile.avatar || null,
      gender: profile.gender ?? 0,
      birthDate: profile.birthDate || null,
      province: profile.province || null,
      city: profile.city || null,
      district: profile.district || null,
      addressDetail: profile.addressDetail || null,
      profileTags: [...(profile.profileTags || [])],
      customTags: [...(profile.customTags || [])],
      onboardingCompleted: true,
    })
    authStore.applyProfile(nextProfile)
    uni.showToast({ title: '已跳过', icon: 'none' })
    setTimeout(() => {
      if (redirectUrl.value) {
        uni.reLaunch({ url: redirectUrl.value })
        return
      }
      uni.reLaunch({ url: '/pages/mine/index' })
    }, 250)
  } catch (error) {
    stepError.value = error instanceof ApiError ? error.message : '跳过失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

function pickAvatarImage() {
  if (avatarUploading.value || submitting.value) {
    return
  }
  stepError.value = ''
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    success: async (result) => {
      const file = normalizeChooseResult(result)[0]
      if (!file?.path) {
        stepError.value = '未获取到可上传的头像图片'
        return
      }
      await uploadAvatarFile(file)
    },
    fail: () => {
      stepError.value = '未选择图片'
    },
  })
}

function selectDefaultAvatar(url: string) {
  form.avatar = url
}

async function tryGenerateAiAvatar() {
  if (avatarUploading.value || submitting.value || aiAvatarLoading.value || aiPromptPreviewLoading.value) {
    return
  }
  stepError.value = ''
  if (!aiAvatarPolicy.value) {
    await loadAiAvatarPolicy()
  }
  if (aiAvatarPolicy.value && !aiAvatarPolicy.value.enabled) {
    stepError.value = 'AI 头像功能暂未开放，请改用相册或默认头像'
    return
  }
  const payload: AiAvatarGeneratePayload = {
    style: buildAiAvatarStyleHint(),
    birthDate: birthDateValue.value || undefined,
    gender: form.gender as 0 | 1 | 2,
    profileTags: [...form.profileTags],
  }
  aiPromptPreviewLoading.value = true
  try {
    aiPromptPreview.value = await previewAiAvatarPrompt(payload)
    pendingAiPayload.value = payload
    aiPromptPreviewVisible.value = true
  } catch (error) {
    stepError.value = error instanceof ApiError ? error.message : '提示词预览失败，请稍后重试'
  } finally {
    aiPromptPreviewLoading.value = false
  }
}

function closeAiPromptPreview() {
  if (aiAvatarLoading.value) {
    return
  }
  aiPromptPreviewVisible.value = false
}

async function confirmGenerateAiAvatar() {
  if (!pendingAiPayload.value || aiAvatarLoading.value) {
    return
  }
  stepError.value = ''
  aiAvatarLoading.value = true
  try {
    const result = await generateAiAvatar(pendingAiPayload.value)
    aiAvatarPolicy.value = result
    form.avatar = result.avatarUrl || defaultAvatarOptions[Math.floor(Math.random() * defaultAvatarOptions.length)]
    aiPromptPreviewVisible.value = false
    const paidSuffix = result.chargeType === 'PAID' && result.chargedCredit > 0 ? `，已扣 ${result.chargedCredit} 积分` : ''
    uni.showToast({ title: `AI 头像已生成${paidSuffix}`, icon: 'none' })
  } catch (error) {
    stepError.value = error instanceof ApiError ? error.message : 'AI 头像生成失败，请稍后重试'
  } finally {
    aiAvatarLoading.value = false
  }
}

function buildAiAvatarStyleHint() {
  const tags = form.profileTags
  if (tags.some((tag) => ['学霸', '自律', '卷王', '考研党'].includes(tag))) {
    return 'Q版学院风，冷静理性'
  }
  if (tags.some((tag) => ['行动派', '直播课', '训练营', '副业变现'].includes(tag))) {
    return 'Q版活力风，热情明快'
  }
  if (tags.some((tag) => ['慢热型', '夜猫子', '图文专栏', '兴趣提升'].includes(tag))) {
    return 'Q版治愈风，温柔松弛'
  }
  return 'Q版动漫，清爽高级感'
}

async function uploadAvatarFile(file: LocalAvatarFile) {
  const previousAvatar = form.avatar
  form.avatar = file.path
  avatarUploading.value = true
  avatarUploadProgress.value = 0
  try {
    const uploadedUrl = await uploadImageToOss({
      scene: 'user-avatar',
      file,
      onProgress: (progress) => {
        avatarUploadProgress.value = progress
      },
    })
    form.avatar = uploadedUrl
    uni.showToast({ title: '头像上传成功', icon: 'success' })
  } catch (error) {
    form.avatar = previousAvatar
    stepError.value = error instanceof ApiError ? error.message : '头像上传失败，请重试'
  } finally {
    avatarUploading.value = false
    avatarUploadProgress.value = 0
  }
}

async function finishOnboarding() {
  if (avatarUploading.value || submitting.value) {
    return
  }
  stepError.value = ''
  if (!form.avatar) {
    stepError.value = '请选择或上传头像后再继续'
    return
  }
  await saveOnboarding()
}

async function saveOnboarding() {
  submitting.value = true
  stepError.value = ''
  try {
    const profile = await updateProfile({
      nickname: form.nickname.trim(),
      avatar: form.avatar || null,
      gender: form.gender,
      birthDate: birthDateValue.value || authStore.profile?.birthDate || null,
      province: form.province || null,
      city: form.city || null,
      district: form.district || null,
      addressDetail: form.addressDetail || null,
      profileTags: [...form.profileTags],
      customTags: [...form.customTags],
      onboardingCompleted: true,
    })
    authStore.applyProfile(profile)
    uni.showToast({ title: '已完成', icon: 'success' })
    setTimeout(() => {
      if (redirectUrl.value) {
        uni.reLaunch({ url: redirectUrl.value })
        return
      }
      uni.reLaunch({ url: '/pages/mine/index' })
    }, 250)
  } catch (error) {
    stepError.value = error instanceof ApiError ? error.message : '保存失败，请重试'
  } finally {
    submitting.value = false
  }
}

function normalizeChooseResult(result: any) {
  if (Array.isArray(result.tempFiles) && result.tempFiles.length) {
    return result.tempFiles.map((file: any) => ({
      path: file.path || '',
      size: file.size,
      name: file.name,
    }))
  }
  if (Array.isArray(result.tempFilePaths) && result.tempFilePaths.length) {
    return result.tempFilePaths.map((path: string) => ({ path }))
  }
  return []
}
</script>

<style scoped lang="scss">
.onboarding-page {
  min-height: 100vh;
  background: linear-gradient(180deg, #eef7fb 0%, #f8f9fc 18%, #f6f7fb 100%);
}

.onboarding-top {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: calc(28rpx + env(safe-area-inset-top)) 40rpx 26rpx;
}

.top-back {
  width: 60rpx;
  color: #11111a;
  font-size: 56rpx;
  line-height: 1;
}

.top-progress {
  flex: 1;
  display: flex;
  gap: 12rpx;
}

.top-progress-item {
  height: 12rpx;
  flex: 1;
  border-radius: 10rpx;
  background: rgba(20, 22, 34, 0.12);
}

.top-progress-item--active {
  background: #161824;
}

.top-skip {
  width: 90rpx;
  text-align: right;
  color: rgba(18, 20, 30, 0.35);
  font-size: 34rpx;
}

.state-wrap {
  margin: 120rpx 40rpx;
  padding: 54rpx;
  border-radius: 36rpx;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 18rpx 42rpx rgba(14, 17, 28, 0.08);
}

.state-wrap--error {
  border: 2rpx solid rgba(222, 84, 102, 0.25);
}

.state-title {
  color: #151825;
  font-size: 42rpx;
  font-weight: 600;
}

.state-desc {
  margin-top: 14rpx;
  color: rgba(22, 24, 37, 0.58);
  font-size: 30rpx;
  line-height: 1.5;
}

.onboarding-scroll {
  height: calc(100vh - env(safe-area-inset-top) - 124rpx);
}

.onboarding-content {
  padding: 20rpx 40rpx calc(80rpx + env(safe-area-inset-bottom));
}

.page-title {
  color: #11131f;
  font-size: 66rpx;
  font-weight: 600;
}

.page-subtitle {
  margin-top: 12rpx;
  color: rgba(17, 19, 31, 0.5);
  font-size: 30rpx;
}

.soul-card {
  margin-top: 34rpx;
  padding: 34rpx 32rpx;
  border-radius: 44rpx;
  background: linear-gradient(160deg, #171923 0%, #1a1d2a 100%);
  box-shadow: inset 0 0 0 1rpx rgba(255, 255, 255, 0.06);
}

.soul-card--birth {
  margin-top: 30rpx;
  padding-bottom: 30rpx;
}

.field-label {
  color: rgba(246, 248, 255, 0.66);
  font-size: 34rpx;
}

.nickname-row {
  margin-top: 24rpx;
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.nickname-input {
  flex: 1;
  height: 86rpx;
  color: #f6f7ff;
  font-size: 56rpx;
  font-weight: 600;
}

.field-placeholder {
  color: rgba(244, 247, 255, 0.34);
}

.random-icon {
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.9);
  color: #151722;
  font-size: 36rpx;
  text-align: center;
  line-height: 58rpx;
}

.birth-picker-wrap {
  position: relative;
  margin-top: 22rpx;
  height: 234rpx;
  border-radius: 28rpx;
  overflow: hidden;
  background: #10131d;
}

.birth-picker {
  height: 234rpx;
  background: transparent;
}

:deep(.uni-picker-view-content) {
  background: transparent !important;
}

:deep(.uni-picker-view-indicator) {
  background: transparent !important;
  border-top: none !important;
  border-bottom: none !important;
}

:deep(.uni-picker-view-mask) {
  background-image: none !important;
}

.birth-picker__item {
  height: 74rpx;
  text-align: center;
  line-height: 74rpx;
  font-size: 54rpx;
  color: rgba(255, 255, 255, 0.26);
  transition: color 0.18s ease;
}

.birth-picker__item--active {
  color: #f7f8ff;
}

.birth-picker__focus-bar {
  position: absolute;
  left: 20rpx;
  right: 20rpx;
  top: 50%;
  height: 74rpx;
  transform: translateY(-50%);
  border-radius: 20rpx;
  background: rgba(255, 255, 255, 0.16);
  box-shadow: inset 0 0 0 1rpx rgba(255, 255, 255, 0.08);
  pointer-events: none;
  z-index: 2;
}

.birth-picker__mask {
  position: absolute;
  left: 0;
  right: 0;
  height: 80rpx;
  pointer-events: none;
  z-index: 3;
}

.birth-picker__mask--top {
  top: 0;
  background: linear-gradient(180deg, rgba(16, 19, 29, 0.95) 0%, rgba(16, 19, 29, 0) 100%);
}

.birth-picker__mask--bottom {
  bottom: 0;
  background: linear-gradient(0deg, rgba(16, 19, 29, 0.95) 0%, rgba(16, 19, 29, 0) 100%);
}

.gender-row {
  margin-top: 30rpx;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24rpx;
}

.gender-btn {
  height: 110rpx;
  border-radius: 30rpx;
  background: rgba(22, 24, 34, 0.06);
  color: #171a26;
  font-size: 54rpx;
  text-align: center;
  line-height: 110rpx;
}

.gender-btn--active {
  background: #171924;
  color: #f6f7ff;
}

.tag-section {
  margin-top: 30rpx;
}

.tag-title {
  color: rgba(25, 27, 38, 0.56);
  font-size: 34rpx;
}

.tag-list {
  margin-top: 18rpx;
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
}

.tag-chip {
  min-width: 136rpx;
  height: 76rpx;
  padding: 0 28rpx;
  border: 2rpx solid rgba(20, 22, 32, 0.34);
  border-radius: 38rpx;
  color: #1a1c29;
  font-size: 34rpx;
  text-align: center;
  line-height: 72rpx;
}

.tag-chip--active {
  background: #151823;
  border-color: #151823;
  color: #f8f8ff;
}

.avatar-stage {
  margin-top: 34rpx;
  padding: 30rpx;
  border-radius: 44rpx;
  background: rgba(255, 255, 255, 0.66);
  box-shadow: 0 20rpx 40rpx rgba(15, 18, 30, 0.08);
}

.avatar-preview-ring {
  width: 360rpx;
  height: 360rpx;
  margin: 16rpx auto 0;
  padding: 14rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, rgba(24, 27, 40, 0.08) 0%, rgba(142, 106, 172, 0.14) 100%);
}

.avatar-preview {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  background: #f2f4ff;
}

.avatar-preview--empty {
  color: rgba(23, 25, 34, 0.35);
  font-size: 120rpx;
  text-align: center;
  line-height: 332rpx;
}

.avatar-method-row {
  margin-top: 30rpx;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
}

.method-btn {
  height: 76rpx;
  border-radius: 22rpx;
  border: 2rpx solid rgba(19, 21, 32, 0.24);
  background: rgba(255, 255, 255, 0.72);
  color: #171a25;
  font-size: 28rpx;
  line-height: 72rpx;
}

.avatar-swiper-title {
  margin-top: 24rpx;
  color: rgba(20, 22, 33, 0.55);
  font-size: 28rpx;
}

.ai-policy-tip {
  margin-top: 16rpx;
  color: rgba(20, 22, 33, 0.58);
  font-size: 26rpx;
  line-height: 1.5;
}

.avatar-swiper {
  margin-top: 14rpx;
  white-space: nowrap;
}

.avatar-swiper-track {
  display: inline-flex;
  gap: 18rpx;
}

.avatar-thumb-wrap {
  width: 126rpx;
  height: 126rpx;
  padding: 6rpx;
  border-radius: 24rpx;
  border: 2rpx solid transparent;
  background: rgba(255, 255, 255, 0.66);
}

.avatar-thumb-wrap--active {
  border-color: #121521;
}

.avatar-thumb {
  width: 100%;
  height: 100%;
  border-radius: 18rpx;
}

.error-text {
  margin-top: 20rpx;
  color: #d1435f;
  font-size: 28rpx;
}

.prompt-preview-mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  display: flex;
  align-items: flex-end;
  background: rgba(10, 11, 18, 0.42);
}

.prompt-preview-sheet {
  width: 100%;
  border-radius: 30rpx 30rpx 0 0;
  background: #f7f8fc;
  padding: 30rpx 28rpx calc(28rpx + env(safe-area-inset-bottom));
}

.prompt-preview-title {
  color: #131622;
  font-size: 36rpx;
  font-weight: 600;
}

.prompt-preview-subtitle {
  margin-top: 8rpx;
  color: rgba(19, 22, 34, 0.55);
  font-size: 26rpx;
}

.prompt-preview-scroll {
  max-height: 560rpx;
  margin-top: 18rpx;
  padding: 18rpx;
  border-radius: 18rpx;
  background: #ffffff;
}

.prompt-preview-item {
  margin-bottom: 12rpx;
  color: #232637;
  font-size: 26rpx;
  line-height: 1.6;
}

.prompt-preview-item--full {
  margin-top: 10rpx;
  margin-bottom: 0;
}

.prompt-preview-label {
  color: rgba(19, 22, 34, 0.6);
}

.prompt-preview-full {
  margin-top: 8rpx;
  padding: 16rpx;
  border-radius: 14rpx;
  background: #f2f4fa;
  color: #141824;
  font-size: 25rpx;
  line-height: 1.6;
}

.prompt-preview-actions {
  margin-top: 20rpx;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14rpx;
}

.prompt-cancel-btn,
.prompt-confirm-btn {
  height: 84rpx;
  border-radius: 22rpx;
  font-size: 30rpx;
  line-height: 84rpx;
}

.prompt-cancel-btn {
  border: 2rpx solid rgba(20, 22, 33, 0.2);
  background: #ffffff;
  color: #1a1c28;
}

.prompt-confirm-btn {
  border: none;
  background: #151823;
  color: #f7f8ff;
}

.next-btn {
  width: 100%;
  height: 102rpx;
  margin-top: 42rpx;
  margin-bottom: 24rpx;
  border: none;
  border-radius: 999rpx;
  background: #151823;
  color: rgba(255, 255, 255, 0.94);
  font-size: 42rpx;
  line-height: 102rpx;
}

.next-btn--strong {
  background: #151823;
}

.next-btn[disabled] {
  opacity: 0.56;
}

.primary-btn {
  width: 100%;
  height: 86rpx;
  margin-top: 26rpx;
  border: none;
  border-radius: 24rpx;
  background: #171924;
  color: #f6f7ff;
  font-size: 32rpx;
  line-height: 86rpx;
}
</style>
