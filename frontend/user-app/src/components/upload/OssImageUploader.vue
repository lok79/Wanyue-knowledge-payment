<template>
  <view class="oss-uploader">
    <view class="upload-head">
      <text class="label upload-label">{{ title }}</text>
      <text class="helper-text">{{ hintText }}</text>
    </view>

    <view v-if="allItems.length" class="cert-grid">
      <view v-for="item in allItems" :key="item.id" class="cert-item">
        <image class="cert-image" :src="item.previewUrl" mode="aspectFill" @tap="previewItem(item)" />
        <view v-if="item.status === 'uploading'" class="progress-mask">
          <text>{{ item.progress }}%</text>
        </view>
        <view v-if="item.status === 'failed'" class="progress-mask failed">
          <text>上传失败</text>
        </view>
        <button
          class="cert-remove"
          :disabled="disabled || item.status === 'uploading'"
          @tap="removeItem(item)"
        >
          移除
        </button>
      </view>
    </view>

    <view v-else class="empty-upload">
      <view class="empty-upload-title">{{ emptyTitle }}</view>
      <view class="empty-upload-desc">{{ emptyDesc }}</view>
    </view>

    <view v-if="errorMsg" class="error-text">{{ errorMsg }}</view>

    <view class="action-stack compact">
      <button class="secondary-btn" :disabled="disabled || uploading || modelValue.length >= maxCount" @tap="pickImages">
        {{ buttonText }}
      </button>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ApiError } from '@/api/http'
import { uploadImagesToOss, type LocalUploadFile } from '@/utils/oss-upload'

interface UploadingItem {
  id: string
  previewUrl: string
  progress: number
  status: 'uploading' | 'failed'
}

const props = withDefaults(defineProps<{
  modelValue: string[]
  scene: string
  title?: string
  hint?: string
  emptyTitle?: string
  emptyDesc?: string
  maxCount?: number
  maxSizeMb?: number
  disabled?: boolean
}>(), {
  title: '图片上传',
  hint: '',
  emptyTitle: '还没有上传图片',
  emptyDesc: '请选择图片并上传，上传成功后会自动保存 OSS 地址。',
  maxCount: 9,
  maxSizeMb: 10,
  disabled: false,
})

const emit = defineEmits<{
  'update:modelValue': [value: string[]]
  'uploading-change': [value: boolean]
  error: [message: string]
}>()

const uploading = ref(false)
const errorMsg = ref('')
const uploadingItems = ref<UploadingItem[]>([])

const uploadedItems = computed(() => props.modelValue.map((url, index) => ({
  id: `uploaded-${index}-${url}`,
  previewUrl: url,
  status: 'uploaded' as const,
})))
const allItems = computed(() => [...uploadedItems.value, ...uploadingItems.value])
const hintText = computed(() => props.hint || `最多 ${props.maxCount} 张，单张不超过 ${props.maxSizeMb}MB。`)
const buttonText = computed(() => {
  if (uploading.value) {
    return '上传中'
  }
  if (props.modelValue.length >= props.maxCount) {
    return `已达 ${props.maxCount} 张上限`
  }
  return props.modelValue.length ? '继续上传图片' : '上传图片'
})

function pickImages() {
  if (props.modelValue.length >= props.maxCount || props.disabled || uploading.value) {
    return
  }
  errorMsg.value = ''
  uni.chooseImage({
    count: props.maxCount - props.modelValue.length,
    sizeType: ['compressed'],
    success: async (result) => {
      const files = normalizeChooseResult(result)
      if (!files.length) {
        return
      }
      await uploadSelectedFiles(files)
    },
    fail: () => {
      errorMsg.value = '未选择图片'
    },
  })
}

async function uploadSelectedFiles(files: LocalUploadFile[]) {
  uploading.value = true
  emit('uploading-change', true)
  uploadingItems.value = files.map((file, index) => ({
    id: `uploading-${Date.now()}-${index}`,
    previewUrl: file.path,
    progress: 0,
    status: 'uploading',
  }))
  try {
    const urls = await uploadImagesToOss({
      scene: props.scene,
      files,
      maxSizeMB: props.maxSizeMb,
      onFileProgress: (index, progress) => {
        const item = uploadingItems.value[index]
        if (item) {
          item.progress = progress
        }
      },
    })
    emit('update:modelValue', [...props.modelValue, ...urls].slice(0, props.maxCount))
    uploadingItems.value = []
    uni.showToast({ title: '上传成功', icon: 'success' })
  } catch (error) {
    const message = error instanceof ApiError ? error.message : '图片上传失败'
    uploadingItems.value = uploadingItems.value.map((item) => ({ ...item, status: 'failed' }))
    errorMsg.value = message
    emit('error', message)
  } finally {
    uploading.value = false
    emit('uploading-change', false)
  }
}

function normalizeChooseResult(result: UniApp.ChooseImageSuccessCallbackResult): LocalUploadFile[] {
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

function previewItem(item: { previewUrl: string }) {
  const urls = allItems.value.map((current) => current.previewUrl)
  const current = urls.indexOf(item.previewUrl)
  uni.previewImage({ current: current < 0 ? 0 : current, urls })
}

function removeItem(item: { id: string; previewUrl: string; status: string }) {
  if (item.status === 'uploading' || props.disabled) {
    return
  }
  if (item.status === 'failed') {
    uploadingItems.value = uploadingItems.value.filter((current) => current.id !== item.id)
    return
  }
  emit('update:modelValue', props.modelValue.filter((url) => url !== item.previewUrl))
}

function extractFileName(path: string) {
  const normalized = path.replace(/\\/g, '/')
  return normalized.slice(normalized.lastIndexOf('/') + 1) || `image-${Date.now()}.jpg`
}
</script>

<style scoped lang="scss">
.upload-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 24rpx;
}

.upload-label {
  margin-bottom: 0;
}

.helper-text {
  color: var(--wy-faint);
  font-size: 22rpx;
  line-height: 1.4;
  text-align: right;
}

.cert-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18rpx;
  margin-top: 18rpx;
}

.cert-item {
  position: relative;
  overflow: hidden;
  border-radius: 24rpx;
  background: #f3f4f6;
}

.cert-image {
  width: 100%;
  height: 190rpx;
  display: block;
}

.progress-mask {
  position: absolute;
  inset: 0 0 68rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(17, 24, 39, 0.54);
  color: #ffffff;
  font-size: 26rpx;
  font-weight: 700;
}

.progress-mask.failed {
  background: rgba(255, 59, 48, 0.66);
}

.cert-remove {
  min-height: 68rpx;
  border-radius: 0;
  background: rgba(17, 24, 39, 0.92);
  color: #ffffff;
  font-size: 24rpx;
  line-height: 68rpx;
}

.cert-remove[disabled] {
  opacity: 0.62;
}

.empty-upload {
  margin-top: 18rpx;
  padding: 30rpx 28rpx;
  border: 1rpx dashed rgba(17, 24, 39, 0.14);
  border-radius: 24rpx;
  background: rgba(248, 250, 252, 0.86);
}

.empty-upload-title {
  font-size: 28rpx;
  font-weight: 700;
}

.empty-upload-desc {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.55;
}

.action-stack.compact {
  margin-top: 18rpx;
}
</style>
