<template>
  <view class="page-shell">
    <PageHero title="个人资料" />

    <view v-if="loading" class="loading-card fade-up">
      <view class="status-title">正在读取资料</view>
      <view class="status-desc">请稍候，正在准备可编辑内容。</view>
    </view>

    <view v-else-if="loadError" class="error-card fade-up">
      <view class="status-title">资料读取失败</view>
      <view class="status-desc">{{ loadError }}</view>
      <view class="action-stack">
        <button class="secondary-btn" @tap="loadProfile">重新加载</button>
      </view>
    </view>

    <view v-else-if="!authStore.profile" class="empty-card fade-up">
      <view class="status-title">没有资料可编辑</view>
      <view class="status-desc">请先登录，再进入个人资料页。</view>
      <view class="action-stack">
        <button class="primary-btn" @tap="goLogin">去登录</button>
      </view>
    </view>

    <view v-else class="fade-up">
      <view class="section-label">基础信息</view>
      <view class="group-list">
        <view class="group-row">
          <text class="row-label">昵称</text>
          <input v-model.trim="form.nickname" class="group-input" maxlength="64" placeholder="请输入昵称" />
        </view>
        <view class="group-row avatar-row">
          <text class="row-label">头像</text>
          <view class="avatar-main">
            <view class="avatar-preview-wrap">
              <image
                v-if="form.avatar"
                class="avatar-preview"
                :src="avatarPreviewUrl"
                mode="aspectFill"
                lazy-load="false"
              />
              <view v-else class="avatar-preview placeholder">{{ form.nickname.slice(0, 1) || '微' }}</view>
              <text class="avatar-hint">{{ avatarStatusText }}</text>
            </view>
            <view class="avatar-action-row">
              <button class="secondary-btn avatar-picker-btn" :disabled="avatarUploading || submitting" @tap="pickAvatarImage">
                {{ avatarUploading ? '上传中' : '选择图片' }}
              </button>
              <button v-if="form.avatar" class="secondary-btn avatar-picker-btn" :disabled="avatarUploading || submitting" @tap="clearAvatar">
                清空头像
              </button>
            </view>
          </view>
        </view>
        <picker :range="genderOptions" :value="form.gender" @change="handleGenderChange">
          <view class="group-row">
            <text class="row-label">性别</text>
            <text class="row-value">{{ genderOptions[form.gender] }}</text>
            <text class="row-arrow">›</text>
          </view>
        </picker>
        <picker mode="date" :value="form.birthDate || ''" :start="birthDateStart" :end="birthDateEnd" @change="handleBirthDateChange">
          <view class="group-row">
            <text class="row-label">出生日期</text>
            <text class="row-value" :class="{ 'row-placeholder': !form.birthDate }">{{ birthDateLabel }}</text>
            <text class="row-arrow">›</text>
          </view>
        </picker>
        <view class="group-row group-row--navigable" @tap="openTagEditor">
          <text class="row-label">个人标签</text>
          <view class="row-main row-main--tag-preview">
            <view v-if="profileTagPreviewList.length" class="profile-tag-preview">
              <text v-for="tag in profileTagPreviewList" :key="tag" class="profile-tag-preview__item">{{ tag }}</text>
              <text v-if="remainingProfileTagCount > 0" class="profile-tag-preview__item profile-tag-preview__item--muted">+{{ remainingProfileTagCount }}</text>
            </view>
            <text v-else class="row-value row-placeholder">去设置</text>
          </view>
          <text class="row-arrow">›</text>
        </view>
      </view>

      <view class="section-label">地址</view>
      <view class="group-list">
        <view class="group-row">
          <text class="row-label">省</text>
          <input v-model.trim="form.province" class="group-input" maxlength="64" placeholder="请输入省份" />
        </view>
        <view class="group-row">
          <text class="row-label">市</text>
          <input v-model.trim="form.city" class="group-input" maxlength="64" placeholder="请输入城市" />
        </view>
        <view class="group-row">
          <text class="row-label">区</text>
          <input v-model.trim="form.district" class="group-input" maxlength="64" placeholder="请输入区县" />
        </view>
        <view class="group-row textarea-row">
          <text class="row-label">详细地址</text>
          <textarea v-model.trim="form.addressDetail" class="group-textarea" maxlength="255" placeholder="请输入详细地址" />
        </view>
      </view>

      <view v-if="submitError" class="error-text">{{ submitError }}</view>
      <view class="action-stack">
        <button class="primary-btn" :disabled="submitting" @tap="save">
          {{ submitting ? '保存中' : '保存资料' }}
        </button>
        <button class="secondary-btn" :disabled="submitting" @tap="resetFromCache">恢复缓存</button>
      </view>
    </view>

    <view v-if="tagEditorVisible" class="tag-editor-mask" @tap="closeTagEditor">
      <view class="tag-editor-sheet fade-up" @tap.stop>
        <view class="tag-editor-head">
          <view>
            <view class="tag-editor-title">个人标签</view>
            <view class="tag-editor-desc">支持多选，也可以添加你的自定义标签。</view>
          </view>
          <text class="tag-editor-close" @tap="closeTagEditor">×</text>
        </view>

        <scroll-view scroll-y class="tag-editor-scroll">
          <view class="tag-editor-section">
            <view class="tag-editor-section-head">
              <text class="tag-editor-section-title">可选标签</text>
              <text class="tag-editor-section-meta">已选 {{ form.profileTags.length }}/{{ PROFILE_TAG_MAX_SELECTED }}</text>
            </view>
            <view class="tag-editor-chip-list">
              <text
                v-for="tag in allProfileTagOptions"
                :key="tag"
                class="tag-editor-chip"
                :class="{ 'tag-editor-chip--active': form.profileTags.includes(tag) }"
                @tap="toggleProfileTag(tag)"
              >{{ tag }}</text>
            </view>
          </view>

          <view class="tag-editor-section">
            <view class="tag-editor-section-title">添加自定义标签</view>
            <view class="tag-editor-input-row">
              <input
                v-model.trim="customTagInput"
                class="tag-editor-input"
                :maxlength="PROFILE_TAG_MAX_LENGTH"
                placeholder="输入你的标签"
                confirm-type="done"
                @confirm="addCustomTag"
              />
              <button class="secondary-btn tag-editor-add-btn" @tap="addCustomTag">添加</button>
            </view>
            <view class="tag-editor-note">添加后会进入你的可选标签，并默认选中。</view>
          </view>
        </scroll-view>

        <view class="tag-editor-footer">
          <button class="primary-btn" @tap="closeTagEditor">完成</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { updateProfile } from '@/api/user'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import {
  PROFILE_TAG_MAX_CUSTOM,
  PROFILE_TAG_MAX_LENGTH,
  PROFILE_TAG_MAX_SELECTED,
  buildAvailableProfileTags,
  normalizeProfileTag,
  normalizeProfileTagList,
} from '@/constants/profile-tags'
import { useAuthStore } from '@/stores/auth'
import { resolveImageUrl } from '@/utils/media'
import { uploadImageToOss } from '@/utils/oss-upload'

interface LocalAvatarFile {
  path: string
  size?: number
  name?: string
}

const authStore = useAuthStore()
const genderOptions = ['未知', '男', '女']
const loading = ref(false)
const submitting = ref(false)
const avatarUploading = ref(false)
const avatarUploadProgress = ref(0)
const loadError = ref('')
const submitError = ref('')
const tagEditorVisible = ref(false)
const customTagInput = ref('')
const allProfileTagOptions = computed(() => buildAvailableProfileTags(form.customTags))
const profileTagPreviewList = computed(() => form.profileTags.slice(0, 2))
const remainingProfileTagCount = computed(() => Math.max(form.profileTags.length - profileTagPreviewList.value.length, 0))
const avatarPreviewUrl = computed(() => resolveImageUrl(form.avatar, 'avatar'))
const birthDateEnd = new Date().toISOString().slice(0, 10)
const birthDateStart = '1960-01-01'
const birthDateLabel = computed(() => form.birthDate || '请选择')
const avatarStatusText = computed(() => {
  if (avatarUploading.value) {
    return avatarUploadProgress.value > 0 ? `头像上传中 ${avatarUploadProgress.value}%` : '头像上传中...'
  }
  return form.avatar ? '已上传' : '未设置头像'
})
const form = reactive({
  nickname: '',
  avatar: '',
  gender: 0,
  birthDate: '',
  province: '',
  city: '',
  district: '',
  addressDetail: '',
  profileTags: [] as string[],
  customTags: [] as string[],
})

onShow(() => {
  if (!authStore.isLoggedIn) {
    goLogin()
    return
  }
  loadProfile()
})

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  try {
    await authStore.refreshProfile()
    resetFromCache()
  } catch (error) {
    loadError.value = error instanceof ApiError ? error.message : '资料读取失败'
  } finally {
    loading.value = false
  }
}

function resetFromCache() {
  const profile = authStore.profile
  if (!profile) return
  form.nickname = profile.nickname
  form.avatar = profile.avatar || ''
  form.gender = profile.gender
  form.birthDate = profile.birthDate || ''
  form.province = profile.province || ''
  form.city = profile.city || ''
  form.district = profile.district || ''
  form.addressDetail = profile.addressDetail || ''
  form.profileTags = normalizeProfileTagList(profile.profileTags || [], PROFILE_TAG_MAX_SELECTED)
  form.customTags = normalizeProfileTagList(profile.customTags || [], PROFILE_TAG_MAX_CUSTOM)
  customTagInput.value = ''
  tagEditorVisible.value = false
  submitError.value = ''
}

function handleGenderChange(event: { detail: { value: string | number } }) {
  form.gender = Number(event.detail.value)
}

function handleBirthDateChange(event: { detail: { value: string } }) {
  form.birthDate = event.detail.value || ''
}

function pickAvatarImage() {
  if (avatarUploading.value || submitting.value) {
    return
  }
  submitError.value = ''
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    success: async (result) => {
      const [file] = normalizeChooseResult(result)
      if (!file?.path) {
        submitError.value = '未获取到可上传的头像图片'
        return
      }
      await uploadAvatarFile(file)
    },
    fail: () => {
      submitError.value = '未选择图片'
    },
  })
}

async function uploadAvatarFile(file: LocalAvatarFile) {
  const previousAvatar = form.avatar
  form.avatar = file.path
  avatarUploading.value = true
  avatarUploadProgress.value = 0
  submitError.value = ''
  try {
    const uploadedAvatarUrl = await uploadImageToOss({
      scene: 'user-avatar',
      file,
      onProgress: (progress) => {
        avatarUploadProgress.value = progress
      },
    })
    form.avatar = uploadedAvatarUrl
    uni.showToast({ title: '头像已上传', icon: 'success' })
  } catch (error) {
    form.avatar = previousAvatar
    submitError.value = error instanceof ApiError ? error.message : '头像上传失败'
  } finally {
    avatarUploading.value = false
    avatarUploadProgress.value = 0
  }
}

async function save() {
  submitError.value = ''
  if (avatarUploading.value) {
    submitError.value = '头像上传中，请稍候再保存'
    return
  }
  if (!form.nickname) {
    submitError.value = '昵称不能为空'
    return
  }
  submitting.value = true
  try {
    const profile = await updateProfile({
      ...form,
      birthDate: form.birthDate || null,
      profileTags: [...form.profileTags],
      customTags: [...form.customTags],
      onboardingCompleted: true,
    })
    authStore.applyProfile(profile)
    uni.showToast({ title: '已保存', icon: 'success' })
    setTimeout(() => {
      uni.navigateBack()
    }, 350)
  } catch (error) {
    submitError.value = error instanceof ApiError ? error.message : '保存失败'
  } finally {
    submitting.value = false
  }
}

function goLogin() {
  uni.redirectTo({ url: '/pages/login/index' })
}

function clearAvatar() {
  if (avatarUploading.value || submitting.value) {
    return
  }
  form.avatar = ''
  submitError.value = ''
}

function openTagEditor() {
  tagEditorVisible.value = true
  customTagInput.value = ''
}

function closeTagEditor() {
  tagEditorVisible.value = false
  customTagInput.value = ''
}

function toggleProfileTag(tag: string) {
  const currentIndex = form.profileTags.indexOf(tag)
  if (currentIndex >= 0) {
    form.profileTags = form.profileTags.filter((item) => item !== tag)
    return
  }
  if (form.profileTags.length >= PROFILE_TAG_MAX_SELECTED) {
    uni.showToast({ title: `最多选择 ${PROFILE_TAG_MAX_SELECTED} 个标签`, icon: 'none' })
    return
  }
  form.profileTags = [...form.profileTags, tag]
}

function addCustomTag() {
  const normalized = normalizeProfileTag(customTagInput.value)
  if (!normalized) {
    uni.showToast({ title: '请输入标签', icon: 'none' })
    return
  }
  if (normalized.length > PROFILE_TAG_MAX_LENGTH) {
    uni.showToast({ title: `标签最多 ${PROFILE_TAG_MAX_LENGTH} 个字符`, icon: 'none' })
    return
  }
  const tagExists = allProfileTagOptions.value.includes(normalized)
  if (!form.profileTags.includes(normalized) && form.profileTags.length >= PROFILE_TAG_MAX_SELECTED) {
    uni.showToast({ title: `最多选择 ${PROFILE_TAG_MAX_SELECTED} 个标签`, icon: 'none' })
    return
  }
  if (!tagExists) {
    if (form.customTags.length >= PROFILE_TAG_MAX_CUSTOM) {
      uni.showToast({ title: `最多保留 ${PROFILE_TAG_MAX_CUSTOM} 个自定义标签`, icon: 'none' })
      return
    }
    form.customTags = normalizeProfileTagList([...form.customTags, normalized], PROFILE_TAG_MAX_CUSTOM)
  }
  if (!form.profileTags.includes(normalized)) {
    form.profileTags = [...form.profileTags, normalized]
  }
  customTagInput.value = ''
}

function normalizeChooseResult(result: UniApp.ChooseImageSuccessCallbackResult): LocalAvatarFile[] {
  const tempFilePaths = normalizeArray(result.tempFilePaths)
  const tempFiles = normalizeArray(result.tempFiles)
  if (tempFiles.length) {
    return tempFiles.map((file: unknown, index: number) => {
      const maybeFile = file as { path?: string; size?: number; name?: string }
      const path = maybeFile.path || tempFilePaths[index]
      return {
        path,
        size: maybeFile.size,
        name: maybeFile.name || extractFileName(path),
      }
    }).filter((file) => Boolean(file.path))
  }
  return tempFilePaths.map((path) => ({
    path,
    name: extractFileName(path),
  }))
}

function normalizeArray<T>(value: T | T[] | undefined): T[] {
  if (!value) {
    return []
  }
  return Array.isArray(value) ? value : [value]
}

function extractFileName(path: string) {
  const normalized = path.replace(/\\/g, '/')
  return normalized.slice(normalized.lastIndexOf('/') + 1) || `avatar-${Date.now()}.jpg`
}
</script>

<style scoped lang="scss">
.textarea-row {
  align-items: flex-start;
  min-height: 156rpx;
}

.sync-card {
  margin-top: 24rpx;
}

.avatar-row {
  align-items: flex-start;
  padding-top: 24rpx;
  padding-bottom: 24rpx;
}

.avatar-main {
  flex: 1;
  min-width: 0;
}

.avatar-action-row {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  margin-top: 18rpx;
}

.avatar-preview-wrap {
  display: flex;
  align-items: center;
  gap: 18rpx;
}

.avatar-preview {
  width: 88rpx;
  height: 88rpx;
  border-radius: 24rpx;
  flex: none;
}

.avatar-preview.placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #ffffff;
  background: linear-gradient(145deg, #111827, #3b82f6);
  font-size: 34rpx;
  font-weight: 700;
}

.avatar-hint {
  flex: 1;
  min-width: 0;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.5;
  text-align: right;
}

.avatar-picker-btn {
  margin: 0;
}

.textarea-row .row-label {
  padding-top: 30rpx;
}

.error-text {
  padding: 0 8rpx;
}

.group-row--navigable {
  cursor: pointer;
}

.row-main--tag-preview {
  display: flex;
  justify-content: flex-end;
}

.profile-tag-preview {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10rpx;
}

.profile-tag-preview__item {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 48rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1;
}

.profile-tag-preview__item--muted {
  background: rgba(123, 109, 101, 0.08);
  color: var(--wy-muted);
}

.tag-editor-mask {
  position: fixed;
  inset: 0;
  z-index: 30;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  padding: 24rpx;
  background: rgba(37, 25, 21, 0.38);
}

.tag-editor-sheet {
  width: calc(100vw - 48rpx);
  max-width: 820rpx;
  overflow: hidden;
  border-radius: 40rpx;
  background: #fffdfb;
  box-shadow: 0 28rpx 72rpx rgba(37, 25, 21, 0.18);
}

.tag-editor-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20rpx;
  padding: 30rpx 30rpx 0;
}

.tag-editor-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.tag-editor-desc {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.5;
}

.tag-editor-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 18rpx;
  background: rgba(123, 109, 101, 0.08);
  color: var(--wy-muted);
  font-size: 36rpx;
  line-height: 56rpx;
  text-align: center;
}

.tag-editor-scroll {
  width: 100%;
  box-sizing: border-box;
  max-height: 68vh;
  padding: 24rpx 38rpx 0 30rpx;
}

.tag-editor-section + .tag-editor-section {
  margin-top: 28rpx;
}

.tag-editor-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.tag-editor-section-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.tag-editor-section-meta {
  flex: none;
  white-space: nowrap;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.tag-editor-chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  margin-top: 20rpx;
}

.tag-editor-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 64rpx;
  padding: 0 26rpx;
  border: 1rpx solid rgba(123, 109, 101, 0.16);
  border-radius: 999rpx;
  background: #ffffff;
  color: var(--wy-muted);
  font-size: 26rpx;
  font-weight: 700;
}

.tag-editor-chip--active {
  border-color: rgba(251, 84, 79, 0.2);
  background: rgba(251, 84, 79, 0.12);
  color: var(--wy-accent);
}

.tag-editor-input-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 132rpx;
  align-items: center;
  gap: 16rpx;
  width: 100%;
  margin-top: 18rpx;
}

.tag-editor-input {
  width: 100%;
  min-height: 84rpx;
  padding: 0 24rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 24rpx;
  background: #ffffff;
  color: var(--wy-ink);
  font-size: 28rpx;
}

.tag-editor-add-btn {
  width: 132rpx;
  min-width: 132rpx;
  max-width: 132rpx;
  margin: 0;
  padding: 0;
  flex: none;
  text-align: center;
}

.tag-editor-note {
  margin-top: 14rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.5;
}

.tag-editor-footer {
  padding: 24rpx 30rpx 30rpx;
}
</style>
