<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载首页轮播配置。', loading: false, saving: false })
const bannerFileInput = ref(null)
const upload = reactive({
  uploading: false,
  index: -1,
  progress: 0,
  error: '',
  fileName: '',
})
const uploadText = computed(() => {
  if (!upload.uploading) return '选择图片并上传'
  return `上传中 ${upload.progress}%`
})

const themeOptions = [
  { label: '橙金风', value: 'gold' },
  { label: '粉橙风', value: 'rose' },
  { label: '蓝色风', value: 'blue' },
]

const linkOptions = [
  { label: '课程列表', value: 'COURSE_LIST' },
  { label: '直播广场', value: 'LIVE_SQUARE' },
  { label: '新闻资讯', value: 'NEWS_LIST' },
  { label: '自定义页面', value: 'CUSTOM_PATH' },
  { label: '不跳转', value: 'NONE' },
]

function openBannerPicker(index) {
  if (state.loading || state.saving || upload.uploading) return
  upload.index = index
  upload.error = ''
  upload.fileName = ''
  upload.progress = 0
  bannerFileInput.value?.click()
}

function clearBannerImage(item) {
  if (state.loading || state.saving || upload.uploading) return
  item.imageUrl = ''
  if (upload.index >= 0) {
    upload.error = ''
    upload.fileName = ''
    upload.progress = 0
  }
}

async function handleBannerSelected(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  const index = upload.index
  if (index < 0 || index >= workspaceStore.homeBannerList.length) return
  await uploadBannerToOss(workspaceStore.homeBannerList[index], file, index)
}

async function uploadBannerToOss(item, file, index) {
  if (!file.type.startsWith('image/')) {
    upload.error = '仅支持上传图片文件'
    workspaceStore.setNotice('error', upload.error)
    return
  }
  upload.uploading = true
  upload.index = index
  upload.progress = 0
  upload.error = ''
  upload.fileName = file.name
  try {
    const policy = await workspaceStore.api().createOssPolicy({
      scene: 'home-banner',
      fileName: file.name || `home-banner-${Date.now()}.png`,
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
      upload.progress = progress
    })
    // 保存仍然依赖 imageUrl，但界面不展示 URL。
    item.imageUrl = policy.publicUrl
    workspaceStore.setNotice('success', '轮播图片已上传到 OSS。')
  } catch (error) {
    upload.error = error.message || '轮播图片上传失败'
    workspaceStore.setNotice('error', upload.error)
  } finally {
    upload.uploading = false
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

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载首页轮播配置...'
  try {
    await workspaceStore.loadHomeBanners(false)
    state.mode = workspaceStore.homeBannerList.length ? 'normal' : 'empty'
    state.text = workspaceStore.homeBannerList.length
      ? `当前共 ${workspaceStore.homeBannerList.length} 张轮播图。`
      : '暂未配置后台轮播，前台会继续展示内置默认轮播。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function addBanner() {
  workspaceStore.addHomeBanner()
  state.mode = 'normal'
  state.text = `当前共 ${workspaceStore.homeBannerList.length} 张轮播图。`
}

function removeBanner(index) {
  workspaceStore.removeHomeBanner(index)
  state.mode = workspaceStore.homeBannerList.length ? 'normal' : 'empty'
  state.text = workspaceStore.homeBannerList.length
    ? `当前共 ${workspaceStore.homeBannerList.length} 张轮播图。`
    : '当前已删除全部后台轮播，前台会回退到内置默认轮播。'
}

async function save() {
  state.saving = true
  try {
    await workspaceStore.saveHomeBanners()
    state.mode = workspaceStore.homeBannerList.length ? 'normal' : 'empty'
    state.text = workspaceStore.homeBannerList.length
      ? `当前共 ${workspaceStore.homeBannerList.length} 张轮播图。`
      : '已保存为空配置，前台会继续使用内置默认轮播。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.saving = false
  }
}

onMounted(() => {
  if (!workspaceStore.homeBannerList.length) load()
  else {
    state.mode = 'normal'
    state.text = `当前已加载 ${workspaceStore.homeBannerList.length} 张轮播图。`
  }
})
</script>

<template>
  <div class="wy-page">
    <input ref="bannerFileInput" class="wy-file-input" type="file" accept="image/*" @change="handleBannerSelected" />
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">首页轮播</h1>
        <p class="wy-page__desc">按卡片维护首页活动轮播，支持图片、文案、风格、跳转和上下架。若后台未配置，用户端会继续展示当前内置的三张默认轮播。</p>
      </div>
      <div class="wy-toolbar">
        <el-button :loading="state.loading" @click="load">加载轮播</el-button>
        <el-button type="primary" plain @click="addBanner">新增轮播</el-button>
        <el-button type="primary" :loading="state.saving" @click="save">保存轮播</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card v-if="!workspaceStore.homeBannerList.length" class="wy-card" shadow="never">
      <div class="wy-empty-block">
        暂无后台轮播配置。点击右上角“新增轮播”后保存即可生效。
      </div>
    </el-card>

    <div v-else class="banner-grid">
      <el-card
        v-for="(item, index) in workspaceStore.homeBannerList"
        :key="item.id || index"
        class="wy-card banner-card"
        shadow="never"
      >
        <template #header>
          <div class="banner-card__head">
            <div>
              <div class="banner-card__eyebrow">Banner {{ index + 1 }}</div>
              <div class="banner-card__title">{{ item.title || '未填写标题' }}</div>
            </div>
            <div class="banner-card__actions">
              <el-tag :type="item.enabled ? 'success' : 'info'">{{ item.enabled ? '展示中' : '已停用' }}</el-tag>
              <el-button type="danger" link @click="removeBanner(index)">删除</el-button>
            </div>
          </div>
        </template>

        <div class="banner-card__body">
          <div class="banner-preview" :class="`banner-preview--${item.theme || 'gold'}`">
            <el-image v-if="item.imageUrl" class="banner-preview__image" :src="item.imageUrl" fit="cover" />
            <div v-else class="banner-preview__image banner-preview__placeholder">图片预览</div>
            <div class="banner-preview__shade" />
            <div class="banner-preview__coupon">{{ item.corner || '角标' }}</div>
            <div class="banner-preview__content">
              <div v-if="item.eyebrow" class="banner-preview__eyebrow">{{ item.eyebrow }}</div>
              <div class="banner-preview__main">{{ item.title || '请输入主标题' }}</div>
              <div class="banner-preview__sub">{{ item.subtitle || '请输入副标题' }}</div>
              <div v-if="item.chip" class="banner-preview__chip">{{ item.chip }}</div>
            </div>
          </div>

          <div class="banner-form">
            <el-form label-position="top">
              <el-form-item label="轮播图片">
                <div class="banner-upload">
                  <div class="banner-upload__meta">
                    <div class="banner-upload__status">
                      <span v-if="item.imageUrl">已上传，可在左侧预览查看。</span>
                      <span v-else>未上传图片。</span>
                    </div>
                    <div v-if="upload.index === index && upload.fileName" class="banner-upload__file">当前文件：{{ upload.fileName }}</div>
                    <div v-if="upload.index === index && upload.error" class="banner-upload__error">{{ upload.error }}</div>
                  </div>
                  <div class="banner-upload__actions">
                    <el-button type="primary" plain :loading="upload.uploading && upload.index === index" @click="openBannerPicker(index)">
                      {{ upload.index === index ? uploadText : '选择图片并上传' }}
                    </el-button>
                    <el-button :disabled="!item.imageUrl || upload.uploading" @click="clearBannerImage(item)">清除图片</el-button>
                  </div>
                  <el-progress
                    v-if="upload.uploading && upload.index === index"
                    :percentage="upload.progress"
                    :stroke-width="10"
                    status="success"
                  />
                </div>
              </el-form-item>

              <div class="banner-form__grid banner-form__grid--two">
                <el-form-item label="主标题">
                  <el-input v-model="item.title" maxlength="32" placeholder="例如：产品预购" />
                </el-form-item>
                <el-form-item label="副标题">
                  <el-input v-model="item.subtitle" maxlength="120" placeholder="例如：预约享 5 折，买到就是赚到" />
                </el-form-item>
              </div>

              <div class="banner-form__grid banner-form__grid--four">
                <el-form-item label="上方标签">
                  <el-input v-model="item.eyebrow" maxlength="32" placeholder="例如：预约专区" />
                </el-form-item>
                <el-form-item label="按钮文案">
                  <el-input v-model="item.chip" maxlength="24" placeholder="例如：限时专区" />
                </el-form-item>
                <el-form-item label="左侧角标">
                  <el-input v-model="item.corner" maxlength="16" placeholder="例如：550 / LIVE" />
                </el-form-item>
                <el-form-item label="风格">
                  <el-select v-model="item.theme">
                    <el-option v-for="option in themeOptions" :key="option.value" :label="option.label" :value="option.value" />
                  </el-select>
                </el-form-item>
              </div>

              <div class="banner-form__grid banner-form__grid--three">
                <el-form-item label="跳转位置">
                  <el-select v-model="item.linkType">
                    <el-option v-for="option in linkOptions" :key="option.value" :label="option.label" :value="option.value" />
                  </el-select>
                </el-form-item>
                <el-form-item label="排序">
                  <el-input-number v-model="item.sort" :min="0" :max="99" />
                </el-form-item>
                <el-form-item label="是否展示">
                  <el-switch v-model="item.enabled" />
                </el-form-item>
              </div>

              <el-form-item v-if="item.linkType === 'CUSTOM_PATH'" label="自定义页面路径">
                <el-input v-model="item.linkValue" placeholder="例如：/pages/course/list?categoryId=1" />
              </el-form-item>
            </el-form>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.wy-file-input {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  border: 0;
}

.banner-grid {
  display: grid;
  gap: 16px;
}

.banner-card__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.banner-card__eyebrow {
  color: #94a3b8;
  font-size: 12px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.08em;
}

.banner-card__title {
  margin-top: 6px;
  color: #0f172a;
  font-size: 18px;
  font-weight: 700;
}

.banner-card__actions {
  display: flex;
  gap: 10px;
  align-items: center;
}

.banner-card__body {
  display: grid;
  grid-template-columns: minmax(320px, 420px) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.banner-preview {
  position: relative;
  overflow: hidden;
  min-height: 212px;
  border-radius: 22px;
  background: #e5e7eb;
}

.banner-preview__image {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.banner-preview__placeholder {
  display: grid;
  place-items: center;
  color: rgba(255, 255, 255, 0.9);
  font-weight: 700;
  background: linear-gradient(135deg, rgba(15, 23, 42, 0.2), rgba(15, 23, 42, 0.05));
}

.banner-preview__shade {
  position: absolute;
  inset: 0;
}

.banner-preview--gold .banner-preview__shade {
  background: linear-gradient(90deg, rgba(80, 26, 0, 0.12), rgba(80, 26, 0, 0));
}

.banner-preview--rose .banner-preview__shade {
  background: linear-gradient(90deg, rgba(86, 11, 45, 0.18), rgba(86, 11, 45, 0));
}

.banner-preview--blue .banner-preview__shade {
  background: linear-gradient(90deg, rgba(0, 45, 93, 0.18), rgba(0, 45, 93, 0));
}

.banner-preview__coupon {
  position: absolute;
  left: 34px;
  top: 80px;
  z-index: 2;
  width: 72px;
  color: rgba(255, 116, 38, 0.96);
  font-size: 28px;
  font-weight: 900;
  line-height: 1;
  text-align: center;
  transform: rotate(-8deg);
}

.banner-preview__content {
  position: absolute;
  inset: 0;
  z-index: 2;
  padding: 28px 120px 24px 148px;
  color: #fffaf0;
}

.banner-preview__eyebrow {
  display: inline-flex;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.18);
  font-size: 12px;
  font-weight: 700;
}

.banner-preview__main {
  margin-top: 12px;
  font-size: 36px;
  font-weight: 900;
  line-height: 1.04;
  text-shadow: 0 10px 24px rgba(0, 0, 0, 0.18);
}

.banner-preview__sub {
  margin-top: 10px;
  color: rgba(255, 248, 240, 0.92);
  font-size: 14px;
  line-height: 1.65;
}

.banner-preview__chip {
  display: inline-flex;
  margin-top: 14px;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
  color: #fffdf7;
  font-size: 12px;
  font-weight: 700;
}

.banner-form__grid {
  display: grid;
  gap: 12px;
}

.banner-upload {
  display: grid;
  gap: 10px;
}

.banner-upload__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.banner-upload__status {
  color: #334155;
  font-weight: 600;
}

.banner-upload__file {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}

.banner-upload__error {
  margin-top: 4px;
  color: #ef4444;
  font-size: 12px;
  font-weight: 600;
}

.banner-form__grid--two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.banner-form__grid--three {
  grid-template-columns: 1.4fr 180px 160px;
}

.banner-form__grid--four {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

@media (max-width: 1280px) {
  .banner-card__body {
    grid-template-columns: 1fr;
  }

  .banner-form__grid--four {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 820px) {
  .banner-form__grid--two,
  .banner-form__grid--three,
  .banner-form__grid--four {
    grid-template-columns: 1fr;
  }

  .banner-preview__content {
    padding: 24px 108px 20px 136px;
  }

  .banner-preview__main {
    font-size: 30px;
  }
}
</style>
