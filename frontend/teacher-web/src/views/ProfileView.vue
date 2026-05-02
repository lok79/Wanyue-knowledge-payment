<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const avatarFileInput = ref(null)
const form = reactive({
  displayName: '',
  avatarUrl: '',
  intro: '',
  tags: '',
})
const state = reactive({ mode: 'empty', text: '点击加载资料。', loading: false, saving: false })
const avatarUpload = reactive({
  uploading: false,
  progress: 0,
  error: '',
  fileName: '',
})

const avatarUploadText = computed(() => {
  if (avatarUpload.uploading) return `上传中 ${avatarUpload.progress}%`
  return form.avatarUrl ? '重新上传头像' : '上传头像'
})

const avatarInitial = computed(() => form.displayName.trim().slice(0, 1) || '讲')

function resetAvatarUpload() {
  avatarUpload.uploading = false
  avatarUpload.progress = 0
  avatarUpload.error = ''
  avatarUpload.fileName = ''
}

function fill(profile) {
  form.displayName = profile?.displayName || ''
  form.avatarUrl = profile?.avatarUrl || ''
  form.intro = profile?.intro || ''
  form.tags = profile?.tags || ''
  resetAvatarUpload()
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载资料...'
  try {
    const data = await workspaceStore.loadProfile(false)
    fill(data)
    state.mode = 'normal'
    state.text = `资料已加载，更新时间 ${data.updatedAt || '未知'}。`
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function openAvatarPicker() {
  if (state.loading || state.saving || avatarUpload.uploading) return
  avatarFileInput.value?.click()
}

function clearAvatar() {
  if (state.loading || state.saving || avatarUpload.uploading) return
  form.avatarUrl = ''
  avatarUpload.error = ''
  avatarUpload.fileName = ''
}

async function handleAvatarSelected(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  await uploadAvatarToOss(file)
}

async function uploadAvatarToOss(file) {
  if (!file.type.startsWith('image/')) {
    avatarUpload.error = '仅支持上传图片文件'
    workspaceStore.setNotice('error', avatarUpload.error)
    return
  }
  avatarUpload.uploading = true
  avatarUpload.progress = 0
  avatarUpload.error = ''
  avatarUpload.fileName = file.name
  try {
    const policy = await workspaceStore.api().createOssPolicy({
      scene: 'teacher-avatar',
      fileName: file.name || `teacher-avatar-${Date.now()}.png`,
      contentType: file.type || inferContentType(file.name),
    })
    if (policy.maxFileSizeBytes && file.size > policy.maxFileSizeBytes) {
      throw new Error(`图片不能超过 ${formatFileSize(policy.maxFileSizeBytes)}`)
    }
    const formData = new FormData()
    formData.append('key', policy.objectKey)
    formData.append('policy', policy.policy)
    formData.append('OSSAccessKeyId', policy.accessKeyId)
    formData.append('signature', policy.signature)
    formData.append('success_action_status', policy.successActionStatus)
    formData.append('file', file)
    await uploadWithPolicy(policy.host, formData, (progress) => {
      avatarUpload.progress = progress
    })
    form.avatarUrl = policy.publicUrl
    workspaceStore.setNotice('success', '讲师头像已上传。')
  } catch (error) {
    avatarUpload.error = error.message || '讲师头像上传失败'
    workspaceStore.setNotice('error', avatarUpload.error)
  } finally {
    avatarUpload.uploading = false
  }
}

async function save() {
  state.saving = true
  try {
    if (!form.displayName.trim()) {
      throw new Error('展示名称不能为空。')
    }
    const data = await workspaceStore.saveProfile({
      displayName: form.displayName.trim(),
      avatarUrl: form.avatarUrl.trim(),
      intro: form.intro.trim(),
      tags: form.tags.trim(),
    })
    fill(data)
    state.mode = 'normal'
    state.text = `资料已保存，更新时间 ${data.updatedAt || '未知'}。`
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.saving = false
  }
}

function uploadWithPolicy(host, formData, onProgress) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', host, true)
    xhr.upload.addEventListener('progress', (event) => {
      if (!event.lengthComputable) return
      onProgress?.(Math.min(99, Math.round((event.loaded / event.total) * 100)))
    })
    xhr.onreadystatechange = () => {
      if (xhr.readyState !== 4) return
      if (xhr.status >= 200 && xhr.status < 300) {
        onProgress?.(100)
        resolve()
        return
      }
      reject(new Error(`OSS 上传失败，状态码 ${xhr.status || 0}`))
    }
    xhr.onerror = () => reject(new Error('OSS 上传失败，请检查网络或 Bucket CORS 配置'))
    xhr.send(formData)
  })
}

function inferContentType(fileName) {
  const extension = fileName.split('.').pop()?.toLowerCase()
  switch (extension) {
    case 'jpg':
    case 'jpeg':
      return 'image/jpeg'
    case 'png':
      return 'image/png'
    case 'webp':
      return 'image/webp'
    case 'gif':
      return 'image/gif'
    default:
      return 'application/octet-stream'
  }
}

function formatFileSize(bytes) {
  if (!bytes) return '0 B'
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

onMounted(() => {
  if (!workspaceStore.profile) load()
  else {
    fill(workspaceStore.profile)
    state.mode = 'normal'
    state.text = `资料已加载，更新时间 ${workspaceStore.profile.updatedAt || '未知'}。`
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">讲师资料</h1>
      </div>
      <div class="wy-toolbar">
        <el-button :loading="state.loading" @click="load">加载资料</el-button>
        <el-button type="primary" :loading="state.saving" @click="save">保存资料</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-form label-position="top">
        <div class="profile-layout">
          <section class="profile-section profile-section--compact">
            <div class="profile-section__head">
              <h2>基础信息</h2>
            </div>
            <el-form-item label="展示名称" class="profile-field">
              <el-input v-model="form.displayName" maxlength="64" placeholder="请输入讲师展示名称" />
            </el-form-item>
            <el-form-item label="标签" class="profile-field">
              <el-input v-model="form.tags" maxlength="500" placeholder="口语表达, 职场沟通" />
            </el-form-item>
          </section>

          <section class="profile-section profile-section--aside">
            <div class="profile-section__head">
              <h2>讲师头像</h2>
            </div>
            <el-form-item label="头像素材">
              <div class="avatar-uploader">
                <input ref="avatarFileInput" class="avatar-file-input" type="file" accept="image/*" @change="handleAvatarSelected" />
                <div class="avatar-panel">
                  <div class="avatar-preview">
                    <img v-if="form.avatarUrl" :src="form.avatarUrl" alt="讲师头像" class="avatar-preview__image" />
                    <div v-else class="avatar-preview__placeholder">{{ avatarInitial }}</div>
                    <div v-if="avatarUpload.uploading" class="avatar-preview__mask">
                      <div class="avatar-preview__progress">{{ avatarUpload.progress }}%</div>
                    </div>
                  </div>
                  <div class="avatar-actions">
                    <div class="avatar-actions__row">
                      <el-button type="primary" plain :loading="avatarUpload.uploading" @click="openAvatarPicker">{{ avatarUploadText }}</el-button>
                      <el-button v-if="form.avatarUrl" plain @click="clearAvatar">清空头像</el-button>
                    </div>
                    <div v-if="avatarUpload.fileName" class="avatar-actions__meta">当前文件：{{ avatarUpload.fileName }}</div>
                    <div v-if="avatarUpload.error" class="avatar-actions__error">{{ avatarUpload.error }}</div>
                  </div>
                </div>
              </div>
            </el-form-item>
          </section>
        </div>

        <section class="profile-section profile-section--full">
          <div class="profile-section__head">
            <h2>讲师简介</h2>
          </div>
          <el-form-item label="简介内容" class="profile-field">
            <el-input v-model="form.intro" type="textarea" :rows="6" maxlength="1000" placeholder="介绍你的擅长领域、授课风格和代表经验" />
          </el-form-item>
        </section>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.profile-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(320px, 420px);
  gap: 20px;
  align-items: start;
}

.profile-section {
  border: 1px solid #e8eef6;
  border-radius: 20px;
  padding: 22px 24px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98) 0%, #f8fbff 100%);
}

.profile-section--compact {
  min-height: 0;
}

.profile-section--full {
  margin-top: 20px;
}

.profile-section__head {
  margin-bottom: 18px;
}

.profile-section__head h2 {
  margin: 0;
  font-size: 18px;
  color: #0f172a;
}

.profile-section__head p {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.7;
  font-size: 14px;
}

.profile-field :deep(.el-form-item__label) {
  font-weight: 600;
}

.avatar-uploader {
  display: grid;
  gap: 12px;
}

.avatar-file-input {
  display: none;
}

.avatar-panel {
  display: flex;
  gap: 18px;
  align-items: center;
  padding: 18px;
  border-radius: 18px;
  border: 1px solid #dbe3ef;
  background:
    radial-gradient(circle at top left, rgba(34, 197, 94, 0.12), transparent 42%),
    linear-gradient(135deg, #f8fbff 0%, #eef7f1 100%);
}

.avatar-preview {
  position: relative;
  width: 104px;
  height: 104px;
  flex-shrink: 0;
  overflow: hidden;
  border-radius: 999px;
  border: 1px solid #dbe3ef;
  background: linear-gradient(135deg, #dbeafe 0%, #bfdbfe 100%);
  display: grid;
  place-items: center;
}

.avatar-preview__image {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.avatar-preview__placeholder {
  font-size: 36px;
  font-weight: 700;
  color: #1e3a8a;
}

.avatar-preview__mask {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(15, 23, 42, 0.58);
  color: #fff;
}

.avatar-preview__progress {
  font-size: 24px;
  font-weight: 700;
}

.avatar-actions {
  min-width: 0;
  flex: 1;
  display: grid;
  gap: 8px;
}

.avatar-actions__row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.avatar-actions__tip {
  color: #64748b;
  line-height: 1.6;
  font-size: 13px;
}

.avatar-actions__meta {
  color: #475569;
  font-size: 13px;
}

.avatar-actions__error {
  color: #dc2626;
  font-size: 13px;
  font-weight: 600;
}

@media (max-width: 768px) {
  .profile-layout {
    grid-template-columns: 1fr;
  }

  .profile-section {
    padding: 18px;
  }

  .profile-section--full {
    margin-top: 16px;
  }

  .avatar-panel {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
