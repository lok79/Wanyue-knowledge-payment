<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载课程。', loading: false, saving: false, auditLoading: false, lessonLoading: false })
const workflowLabel = {
  DRAFT: '草稿',
  ON_SALE: '售卖中',
  STOP_SALE_PENDING: '停售审核中',
  STOP_SALE: '停售中',
  PENDING: '待审核',
  REJECTED: '被驳回',
  RESHELF_PENDING: '重新上架审核中',
}
const activeStatusTab = ref('DRAFT')
const courseKeyword = ref('')
const editorMode = ref('empty')
const lastSelectedCourseId = ref(null)

const form = reactive({
  categoryId: '',
  title: '',
  coverUrl: '',
  courseType: 'SERIES',
  contentForm: 'VIDEO',
  priceYuan: 0,
  payType: 'FREE',
  trialEnabled: true,
  hot: false,
})
const validation = reactive({
  show: false,
  errors: {
    title: '',
    categoryId: '',
    coverUrl: '',
  },
})
const coverFileInput = ref(null)
const coverUpload = reactive({
  uploading: false,
  progress: 0,
  error: '',
  fileName: '',
})
const lessonDialogVisible = ref(false)
const lessonDialogMode = ref('create')
const editingLessonId = ref(null)
const auditConfirmVisible = ref(false)
const trialLessonPromptVisible = ref(false)
const offShelfConfirmVisible = ref(false)
const pendingDeleteLesson = ref(null)
const expandedLessonId = ref(null)
const lessonVideoFileInput = ref(null)
const offShelfForm = reactive({
  reason: '',
})
const lessonForm = reactive({
  title: '',
  lessonType: 'VIDEO',
  mediaUrl: '',
  vodVideoId: '',
  contentHtml: '',
  externalPlatform: 'BILIBILI',
  externalRef: '',
  externalUrl: '',
  durationSec: 0,
  sort: 0,
  status: 1,
  trial: false,
})
const lessonValidation = reactive({
  title: '',
  media: '',
  contentHtml: '',
  externalUrl: '',
})
const lessonVideoUpload = reactive({
  uploading: false,
  progress: 0,
  fileName: '',
  error: '',
})
const lessonTypeLabelMap = {
  VIDEO: '视频课时',
  AUDIO: '音频课时',
  TEXT: '图文课时',
  LIVE: '直播课时',
  EXTERNAL_VIDEO: '外链视频',
}
const courseTypeLabelMap = {
  SERIES: '系列课',
  CAMP: '训练营',
  LIVE: '直播课',
}

const statusTabs = computed(() => [
  { key: 'DRAFT', label: '草稿', count: workspaceStore.courses.filter((item) => workflowTabKey(item) === 'DRAFT').length },
  { key: 'ON_SALE', label: '售卖中', count: workspaceStore.courses.filter((item) => workflowTabKey(item) === 'ON_SALE').length },
  { key: 'STOP_SALE', label: '停售中', count: workspaceStore.courses.filter((item) => workflowTabKey(item) === 'STOP_SALE').length },
  { key: 'PENDING', label: '审核中', count: workspaceStore.courses.filter((item) => workflowTabKey(item) === 'PENDING').length },
  { key: 'REJECTED', label: '被驳回', count: workspaceStore.courses.filter((item) => workflowTabKey(item) === 'REJECTED').length },
])

const normalizedCourseKeyword = computed(() => courseKeyword.value.trim().toLowerCase())
const visibleCourses = computed(() => {
  const keyword = normalizedCourseKeyword.value
  return workspaceStore.courses.filter((item) => {
    if (workflowTabKey(item) !== activeStatusTab.value) return false
    if (!keyword) return true
    const title = String(item.title || '').toLowerCase()
    const categoryName = String(item.categoryName || '').toLowerCase()
    return title.includes(keyword) || categoryName.includes(keyword)
  })
})
const visibleCourseEmptyText = computed(() => normalizedCourseKeyword.value ? '没有匹配的课程，请换个关键词试试。' : '当前标签暂无课程')
const isCreateMode = computed(() => editorMode.value === 'create')
const isEditMode = computed(() => editorMode.value === 'edit' && !!workspaceStore.currentCourse)
const isEmptyMode = computed(() => editorMode.value === 'empty')
const isEditableCourse = computed(() => isEditMode.value && ['DRAFT', 'REJECTED', 'STOP_SALE'].includes(workspaceStore.currentCourse?.workflowStatus))
const isPublishedCourse = computed(() => isEditMode.value && workspaceStore.currentCourse?.workflowStatus === 'ON_SALE')
const isPendingOffShelf = computed(() => isEditMode.value && workspaceStore.currentCourse?.workflowStatus === 'STOP_SALE_PENDING')
const isFormLocked = computed(() => isEditMode.value && !isEditableCourse.value)
const panelTitle = computed(() => {
  if (isCreateMode.value) return '新增课程'
  if (isEditableCourse.value) return '修改课程'
  if (isEditMode.value) return '课程详情'
  return `${statusTabs.value.find((item) => item.key === activeStatusTab.value)?.label || '课程'}列表`
})
const saveButtonText = computed(() => (isCreateMode.value ? '创建课程' : '保存修改'))
const canSaveCourse = computed(() => isCreateMode.value || (isEditMode.value && !isFormLocked.value))
const canSubmitAudit = computed(() => isEditMode.value && ['DRAFT', 'REJECTED', 'STOP_SALE'].includes(workspaceStore.currentCourse?.workflowStatus))
const canCreateLesson = computed(() => isEditMode.value && ['DRAFT', 'REJECTED', 'STOP_SALE'].includes(workspaceStore.currentCourse?.workflowStatus))
const canRequestOffShelf = computed(() => isPublishedCourse.value)
const isPaidCourse = computed(() => form.payType === 'PAID')
const isVideoLesson = computed(() => lessonForm.lessonType === 'VIDEO')
const isAudioLesson = computed(() => lessonForm.lessonType === 'AUDIO')
const isTextLesson = computed(() => lessonForm.lessonType === 'TEXT')
const isExternalVideoLesson = computed(() => lessonForm.lessonType === 'EXTERNAL_VIDEO')
const coverUploadText = computed(() => {
  if (coverUpload.uploading) return `上传中 ${coverUpload.progress}%`
  return form.coverUrl ? '重新上传封面' : '上传封面图'
})
const lessonVideoUploadText = computed(() => {
  if (lessonVideoUpload.uploading) return `上传中 ${lessonVideoUpload.progress}%`
  return lessonForm.vodVideoId ? '重新上传视频' : '上传视频到阿里云 VOD'
})
const lessonDialogTitle = computed(() => lessonDialogMode.value === 'edit' ? '编辑课时' : '新增课时')
const lessonSubmitText = computed(() => lessonDialogMode.value === 'edit' ? '保存修改' : '保存课时')
const currentLockTip = computed(() => {
  if (!isEditMode.value || isEditableCourse.value) return ''
  if (workspaceStore.currentCourse?.workflowStatus === 'STOP_SALE_PENDING') {
    return '课程已提交停售申请，等待后台通过后会自动生成编辑版。'
  }
  if (workspaceStore.currentCourse?.workflowStatus === 'RESHELF_PENDING') {
    return '课程重新上架审核中，审核完成前暂不可继续修改。'
  }
  if (workspaceStore.currentCourse?.workflowStatus === 'ON_SALE') {
    return '当前课程正在售卖中。如需修改核心内容，请先申请停售，审核通过后再编辑编辑版。'
  }
  return '课程审核中，暂不允许修改。'
})

const currentCourseLabel = computed(() => {
  if (isCreateMode.value) return '当前为新增课程模式，保存后会生成草稿。'
  if (!workspaceStore.currentCourse) return `当前标签暂无${statusTabs.value.find((item) => item.key === activeStatusTab.value)?.label || ''}课程。`
  const item = workspaceStore.currentCourse
  if (item.workflowStatus === 'STOP_SALE_PENDING') {
    return `当前课程：停售申请审核中${item.offShelfReason ? `，申请原因：${item.offShelfReason}` : ''}`
  }
  if (item.workflowStatus === 'STOP_SALE') {
    if (item.draftAuditRemark) {
      return `当前课程：停售中，可继续修改编辑版；上次重新上架申请被驳回，原因：${item.draftAuditRemark}`
    }
    return '当前课程：停售中，新用户不可购买，已购学员仍可学习正式版。'
  }
  if (item.workflowStatus === 'REJECTED') {
    return `当前课程：被驳回${item.auditRemark ? `，驳回原因：${item.auditRemark}` : ''}`
  }
  if (item.workflowStatus === 'PENDING') {
    return '当前课程：待审核，审核通过后才会重新上架。'
  }
  if (item.workflowStatus === 'RESHELF_PENDING') {
    return '当前课程：重新上架审核中，审核通过后会发布新的课程版本。'
  }
  if (item.workflowStatus === 'DRAFT') {
    return '当前课程：草稿，可继续编辑并重新提交审核。'
  }
  if (item.workflowStatus === 'ON_SALE' && item.offShelfStatus === 2) {
    return `当前课程：售卖中，停售申请被驳回${item.offShelfAuditRemark ? `，原因：${item.offShelfAuditRemark}` : ''}`
  }
  return `当前课程：${workflowLabel[item.workflowStatus] || item.workflowStatus}`
})

function workflowTabKey(course) {
  const status = course?.workflowStatus
  if (status === 'DRAFT') return 'DRAFT'
  if (status === 'ON_SALE') return 'ON_SALE'
  if (status === 'STOP_SALE') return 'STOP_SALE'
  if (status === 'REJECTED') return 'REJECTED'
  return 'PENDING'
}

function courseSubStatus(course) {
  if (course.workflowStatus === 'STOP_SALE_PENDING') return '停售审核中'
  if (course.workflowStatus === 'RESHELF_PENDING') return '重新上架审核中'
  if (course.workflowStatus === 'STOP_SALE' && course.draftAuditRemark) return '重新上架曾被驳回'
  if (course.workflowStatus === 'ON_SALE' && course.offShelfStatus === 2) return '停售申请已驳回'
  return ''
}

function centToYuanValue(priceCent) {
  const amount = Number(priceCent || 0)
  return Number.isFinite(amount) ? Number((amount / 100).toFixed(2)) : 0
}

function yuanToCent(priceYuan) {
  const amount = Number(priceYuan || 0)
  if (!Number.isFinite(amount) || amount <= 0) return 0
  return Math.round(amount * 100)
}

function fillForm(course = null) {
  resetValidation()
  resetCoverUpload()
  if (!course) {
    form.categoryId = workspaceStore.categories[0]?.id || ''
    form.title = ''
    form.coverUrl = ''
    form.courseType = 'SERIES'
    form.contentForm = 'VIDEO'
    form.priceYuan = 0
    form.payType = 'FREE'
    form.trialEnabled = true
    form.hot = false
    return
  }
  form.categoryId = course.categoryId
  form.title = course.title
  form.coverUrl = course.coverUrl
  form.courseType = course.courseType
  form.contentForm = course.contentForm
  form.priceYuan = centToYuanValue(course.priceCent)
  form.payType = course.payType
  form.trialEnabled = !!course.trialEnabled
  form.hot = !!course.hot
}

function payload() {
  return {
    categoryId: Number(form.categoryId),
    title: form.title.trim(),
    coverUrl: form.coverUrl.trim(),
    courseType: form.courseType,
    contentForm: form.contentForm,
    priceCent: form.payType === 'PAID' ? yuanToCent(form.priceYuan) : 0,
    payType: form.payType,
    trialEnabled: !!form.trialEnabled,
    hot: !!form.hot,
  }
}

function resetValidation() {
  validation.show = false
  validation.errors.title = ''
  validation.errors.categoryId = ''
  validation.errors.coverUrl = ''
}

function resetCoverUpload() {
  coverUpload.uploading = false
  coverUpload.progress = 0
  coverUpload.error = ''
  coverUpload.fileName = ''
}

const validationSummary = computed(() => {
  const fields = []
  if (validation.errors.title) fields.push('课程标题')
  if (validation.errors.categoryId) fields.push('课程分类')
  if (validation.errors.coverUrl) fields.push('封面图 URL')
  return fields
})

function validateCourseForm(body) {
  resetValidation()
  if (!body.title) {
    validation.errors.title = '请填写课程标题'
  }
  if (!body.categoryId) {
    validation.errors.categoryId = '请选择课程分类'
  }
  if (!body.coverUrl) {
    validation.errors.coverUrl = '请先上传课程封面图'
  }
  validation.show = !!(validation.errors.title || validation.errors.categoryId || validation.errors.coverUrl)
  return !validation.show
}

function clearCoverValidation() {
  validation.errors.coverUrl = ''
  validation.show = !!validationSummary.value.length
}

function openCoverPicker() {
  if (isFormLocked.value || coverUpload.uploading) return
  coverFileInput.value?.click()
}

async function handleCoverSelected(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  await uploadCoverToOss(file)
}

async function uploadCoverToOss(file) {
  if (!file.type.startsWith('image/')) {
    coverUpload.error = '仅支持上传图片文件'
    workspaceStore.setNotice('error', coverUpload.error)
    return
  }
  coverUpload.uploading = true
  coverUpload.progress = 0
  coverUpload.error = ''
  coverUpload.fileName = file.name
  try {
    const policy = await workspaceStore.api().createOssPolicy({
      scene: 'course-cover',
      fileName: file.name || `course-cover-${Date.now()}.png`,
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
      coverUpload.progress = progress
    })
    form.coverUrl = policy.publicUrl
    clearCoverValidation()
    workspaceStore.setNotice('success', '封面图已上传到阿里 OSS。')
  } catch (error) {
    coverUpload.error = error.message || '封面图上传失败'
    workspaceStore.setNotice('error', coverUpload.error)
  } finally {
    coverUpload.uploading = false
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

function formatLessonType(type) {
  return lessonTypeLabelMap[type] || type || '未知课时'
}

function formatLessonDuration(durationSec) {
  const total = Math.max(0, Number(durationSec || 0))
  if (!total) return '未填写'
  if (total < 60) return `${total} 秒`
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = total % 60
  const parts = []
  if (hour) parts.push(`${hour} 小时`)
  if (minute) parts.push(`${minute} 分`)
  if (second || !parts.length) parts.push(`${second} 秒`)
  return parts.join(' ')
}

function toggleLessonExpanded(lessonId) {
  expandedLessonId.value = expandedLessonId.value === lessonId ? null : lessonId
}

function isLessonExpanded(lessonId) {
  return expandedLessonId.value === lessonId
}

function collapseLessonDrawer() {
  expandedLessonId.value = null
}

function hasLessonDetails(lesson) {
  return Boolean(
    lesson?.vodVideoId
    || lesson?.mediaUrl
    || lesson?.externalUrl
    || lesson?.externalRef
    || lesson?.contentHtml,
  )
}

function resetLessonValidation() {
  lessonValidation.title = ''
  lessonValidation.media = ''
  lessonValidation.contentHtml = ''
  lessonValidation.externalUrl = ''
}

function resetLessonVideoUpload() {
  lessonVideoUpload.uploading = false
  lessonVideoUpload.progress = 0
  lessonVideoUpload.fileName = ''
  lessonVideoUpload.error = ''
}

function resetLessonForm() {
  resetLessonValidation()
  resetLessonVideoUpload()
  lessonForm.title = ''
  lessonForm.lessonType = 'VIDEO'
  lessonForm.mediaUrl = ''
  lessonForm.vodVideoId = ''
  lessonForm.contentHtml = ''
  lessonForm.externalPlatform = 'BILIBILI'
  lessonForm.externalRef = ''
  lessonForm.externalUrl = ''
  lessonForm.durationSec = 0
  lessonForm.sort = (workspaceStore.currentCourse?.lessons?.length || 0) + 1
  lessonForm.status = 1
  lessonForm.trial = false
}

function openLessonDialog() {
  if (!canCreateLesson.value) return
  lessonDialogMode.value = 'create'
  editingLessonId.value = null
  resetLessonForm()
  lessonDialogVisible.value = true
}

function closeLessonDialog() {
  lessonDialogVisible.value = false
}

function closeAuditConfirm() {
  auditConfirmVisible.value = false
}

function closeTrialLessonPrompt() {
  trialLessonPromptVisible.value = false
}

function closeOffShelfConfirm() {
  offShelfConfirmVisible.value = false
  offShelfForm.reason = ''
}

function closeDeleteConfirm() {
  pendingDeleteLesson.value = null
}

function openEditLessonDialog(lesson) {
  if (!canCreateLesson.value) return
  lessonDialogMode.value = 'edit'
  editingLessonId.value = lesson.id
  resetLessonValidation()
  resetLessonVideoUpload()
  lessonForm.title = lesson.title || ''
  lessonForm.lessonType = lesson.lessonType || 'VIDEO'
  lessonForm.mediaUrl = lesson.mediaUrl || ''
  lessonForm.vodVideoId = lesson.vodVideoId || ''
  lessonForm.contentHtml = lesson.contentHtml || ''
  lessonForm.externalPlatform = lesson.externalPlatform || 'BILIBILI'
  lessonForm.externalRef = lesson.externalRef || ''
  lessonForm.externalUrl = lesson.externalUrl || ''
  lessonForm.durationSec = lesson.durationSec || 0
  lessonForm.sort = lesson.sort || 0
  lessonForm.status = lesson.previewAvailable ? 1 : 0
  lessonForm.trial = !!lesson.isTrial
  lessonDialogVisible.value = true
}

function openLessonVideoPicker() {
  if (lessonVideoUpload.uploading) return
  lessonVideoFileInput.value?.click()
}

async function handleLessonVideoSelected(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  await uploadLessonVideoFile(file)
}

async function uploadLessonVideoFile(file) {
  if (!file.type.startsWith('video/')) {
    lessonVideoUpload.error = '仅支持上传视频文件'
    workspaceStore.setNotice('error', lessonVideoUpload.error)
    return
  }
  lessonVideoUpload.uploading = true
  lessonVideoUpload.progress = 0
  lessonVideoUpload.fileName = file.name
  lessonVideoUpload.error = ''
  try {
    const detectedDurationSec = await detectVideoDuration(file)
    const result = await workspaceStore.uploadLessonVideo(file, lessonForm.title.trim())
    lessonForm.vodVideoId = result.videoId
    if (detectedDurationSec > 0) {
      lessonForm.durationSec = detectedDurationSec
    }
    lessonValidation.media = ''
    lessonVideoUpload.progress = 100
    lessonVideoUpload.fileName = result.fileName || file.name
    if (detectedDurationSec > 0) {
      workspaceStore.setNotice('success', `视频已上传到阿里云 VOD，并自动识别时长 ${detectedDurationSec} 秒。`)
    }
  } catch (error) {
    lessonVideoUpload.error = error.message || '上传视频失败'
  } finally {
    lessonVideoUpload.uploading = false
  }
}

function detectVideoDuration(file) {
  return new Promise((resolve, reject) => {
    const video = document.createElement('video')
    const objectUrl = URL.createObjectURL(file)
    const clear = () => {
      URL.revokeObjectURL(objectUrl)
      video.removeAttribute('src')
      video.load()
    }
    video.preload = 'metadata'
    video.onloadedmetadata = () => {
      const duration = Number.isFinite(video.duration) ? Math.ceil(video.duration) : 0
      clear()
      resolve(duration)
    }
    video.onerror = () => {
      clear()
      reject(new Error('无法识别当前视频时长，请确认文件格式是否正常'))
    }
    video.src = objectUrl
  })
}

function validateLessonForm() {
  resetLessonValidation()
  if (!lessonForm.title.trim()) {
    lessonValidation.title = '请填写课时标题'
  }
  if (isVideoLesson.value && !lessonForm.vodVideoId) {
    lessonValidation.media = '请先上传视频到阿里云 VOD'
  }
  if (isAudioLesson.value && !lessonForm.mediaUrl.trim()) {
    lessonValidation.media = '请填写音频地址'
  }
  if (isTextLesson.value && !lessonForm.contentHtml.trim()) {
    lessonValidation.contentHtml = '请填写图文内容'
  }
  if (isExternalVideoLesson.value && !lessonForm.externalUrl.trim()) {
    lessonValidation.externalUrl = '请填写外链视频地址'
  }
  return !(lessonValidation.title || lessonValidation.media || lessonValidation.contentHtml || lessonValidation.externalUrl)
}

function lessonPayload() {
  return {
    lessonType: lessonForm.lessonType,
    title: lessonForm.title.trim(),
    mediaUrl: isAudioLesson.value ? lessonForm.mediaUrl.trim() : '',
    vodVideoId: isVideoLesson.value ? lessonForm.vodVideoId : '',
    contentHtml: isTextLesson.value ? lessonForm.contentHtml.trim() : '',
    externalPlatform: isExternalVideoLesson.value ? lessonForm.externalPlatform : '',
    externalRef: isExternalVideoLesson.value ? lessonForm.externalRef.trim() : '',
    externalUrl: isExternalVideoLesson.value ? lessonForm.externalUrl.trim() : '',
    durationSec: Number(lessonForm.durationSec || 0),
    sort: Number(lessonForm.sort || 0),
    status: lessonForm.status,
    trial: !!lessonForm.trial,
  }
}

async function saveLesson() {
  if (!validateLessonForm()) {
    workspaceStore.setNotice('error', '请先补全课时信息。')
    return
  }
  state.lessonLoading = true
  try {
    if (lessonDialogMode.value === 'edit' && editingLessonId.value) {
      await workspaceStore.updateLesson(editingLessonId.value, lessonPayload())
    } else {
      await workspaceStore.createLesson(lessonPayload())
    }
    activeStatusTab.value = workflowTabKey(workspaceStore.currentCourse || {})
    closeLessonDialog()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.lessonLoading = false
  }
}

function enterEditMode(course) {
  if (!course) {
    workspaceStore.clearCurrentCourse()
    editorMode.value = 'empty'
    fillForm()
    return
  }
  workspaceStore.currentCourse = course
  editorMode.value = 'edit'
  activeStatusTab.value = workflowTabKey(course)
  lastSelectedCourseId.value = course.id
  fillForm(course)
}

function startCreateCourse() {
  lastSelectedCourseId.value = workspaceStore.currentCourse?.id || lastSelectedCourseId.value
  activeStatusTab.value = 'DRAFT'
  workspaceStore.clearCurrentCourse()
  editorMode.value = 'create'
  fillForm()
}

async function changeStatusTab(key) {
  activeStatusTab.value = key
  if (isCreateMode.value && key === 'DRAFT') {
    return
  }
  if (workspaceStore.currentCourse && workflowTabKey(workspaceStore.currentCourse) === key) {
    editorMode.value = 'edit'
    fillForm(workspaceStore.currentCourse)
    return
  }
  const nextCourse = visibleCourses.value[0]
  if (nextCourse) {
    await selectCourse(nextCourse.id)
    return
  }
  workspaceStore.clearCurrentCourse()
  editorMode.value = 'empty'
  fillForm()
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载课程...'
  try {
    await workspaceStore.loadCourses(false)
    if (workspaceStore.currentCourse) {
      enterEditMode(workspaceStore.currentCourse)
    } else {
      editorMode.value = 'empty'
      fillForm()
    }
    state.mode = workspaceStore.courses.length ? 'normal' : 'empty'
    state.text = workspaceStore.courses.length ? `已加载 ${workspaceStore.courses.length} 门课程。` : '当前没有课程。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

async function selectCourse(id) {
  try {
    const course = await workspaceStore.selectCourse(id)
    enterEditMode(course)
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  }
}

async function saveCourse() {
  await persistCourseForm({ noticeOnValidationError: true })
}

async function submitAudit() {
  if (!canSubmitAudit.value) return
  const saved = await persistCourseForm({ noticeOnValidationError: true })
  if (!saved) return
  auditConfirmVisible.value = true
}

async function submitOffShelf() {
  if (!canRequestOffShelf.value) return
  offShelfConfirmVisible.value = true
}

async function confirmSubmitAudit() {
  state.auditLoading = true
  try {
    await workspaceStore.submitAudit()
    editorMode.value = 'edit'
    activeStatusTab.value = workflowTabKey(workspaceStore.currentCourse || {})
    fillForm(workspaceStore.currentCourse)
  } catch (error) {
    if (shouldShowTrialLessonPrompt(error)) {
      trialLessonPromptVisible.value = true
    } else {
      workspaceStore.setNotice('error', error.message)
    }
  } finally {
    state.auditLoading = false
    auditConfirmVisible.value = false
  }
}

function shouldShowTrialLessonPrompt(error) {
  const message = String(error?.message || '')
  return error?.code === 'B0409'
    || message.includes('当前课程已开启试看')
    || message.includes('请至少添加一个可试看课时')
}

function openTrialLessonDialog() {
  closeTrialLessonPrompt()
  openLessonDialog()
}

async function confirmSubmitOffShelf() {
  state.auditLoading = true
  try {
    await workspaceStore.submitOffShelf(offShelfForm.reason.trim())
    editorMode.value = 'edit'
    activeStatusTab.value = workflowTabKey(workspaceStore.currentCourse || {})
    fillForm(workspaceStore.currentCourse)
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.auditLoading = false
    closeOffShelfConfirm()
  }
}

async function persistCourseForm(options = {}) {
  const {
    noticeOnValidationError = true,
  } = options

  if (!canSaveCourse.value || state.saving) {
    return false
  }

  state.saving = true
  try {
    const body = payload()
    if (!validateCourseForm(body)) {
      if (noticeOnValidationError) {
        workspaceStore.setNotice('error', '请先补全必填信息后再保存。')
      }
      return false
    }
    await workspaceStore.saveCourse(body)
    editorMode.value = 'edit'
    activeStatusTab.value = workflowTabKey(workspaceStore.currentCourse || {})
    lastSelectedCourseId.value = workspaceStore.currentCourse?.id || lastSelectedCourseId.value
    fillForm(workspaceStore.currentCourse)
    state.mode = 'normal'
    state.text = `已加载 ${workspaceStore.courses.length} 门课程。`
    return true
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
    return false
  } finally {
    state.saving = false
  }
}

async function deleteLesson(lesson) {
  if (!canCreateLesson.value) return
  pendingDeleteLesson.value = lesson
}

async function confirmDeleteLesson() {
  if (!pendingDeleteLesson.value) return
  state.lessonLoading = true
  try {
    await workspaceStore.deleteLesson(pendingDeleteLesson.value.id)
    activeStatusTab.value = workflowTabKey(workspaceStore.currentCourse || {})
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.lessonLoading = false
    pendingDeleteLesson.value = null
  }
}

async function cancelCreateCourse() {
  if (!lastSelectedCourseId.value) {
    editorMode.value = 'empty'
    fillForm()
    return
  }
  await selectCourse(lastSelectedCourseId.value)
}

onMounted(() => {
  load()
})

watch(() => form.payType, (value) => {
  if (value !== 'PAID') {
    form.priceYuan = 0
  }
})

watch(() => lessonForm.lessonType, (value) => {
  resetLessonValidation()
  if (value !== 'VIDEO') {
    lessonForm.vodVideoId = ''
    resetLessonVideoUpload()
  }
  if (value !== 'AUDIO') {
    lessonForm.mediaUrl = ''
  }
  if (value !== 'TEXT') {
    lessonForm.contentHtml = ''
  }
  if (value !== 'EXTERNAL_VIDEO') {
    lessonForm.externalPlatform = 'BILIBILI'
    lessonForm.externalRef = ''
    lessonForm.externalUrl = ''
  }
})

watch(() => workspaceStore.currentCourse?.id, () => {
  collapseLessonDrawer()
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">课程管理</h1>
        <p class="wy-page__desc">草稿课程可直接编辑并提交审核；售卖中的课程如需修改核心内容，必须先申请停售，后台通过后才会生成编辑版，编辑完成再重新提交上架审核。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">加载课程</el-button>
        <el-button @click="startCreateCourse">新建课程</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="course-layout">
      <el-card class="wy-card" shadow="never">
        <div class="course-side">
          <div class="course-tabs">
            <button
              v-for="tab in statusTabs"
              :key="tab.key"
              class="course-tab"
              :class="{ active: activeStatusTab === tab.key }"
              @click="changeStatusTab(tab.key)"
            >
              <span>{{ tab.label }}</span>
              <strong>{{ tab.count }}</strong>
            </button>
          </div>
          <div class="course-search">
            <el-input
              v-model="courseKeyword"
              clearable
              placeholder="搜索课程标题/分类"
            />
          </div>
          <el-scrollbar max-height="860px">
            <div class="course-side__list">
              <div v-if="!visibleCourses.length" class="course-side__empty">
                {{ visibleCourseEmptyText }}
              </div>
              <button
                v-for="course in visibleCourses"
                :key="course.id"
                class="course-side__item"
                :class="{ active: workspaceStore.currentCourse?.id === course.id && isEditMode }"
                @click="selectCourse(course.id)"
              >
                <strong>{{ course.title }}</strong>
                <span>
                  {{ course.categoryName || '未分类' }} · {{ workflowLabel[course.workflowStatus] || course.workflowStatus }}
                  {{ courseSubStatus(course) ? ` · ${courseSubStatus(course)}` : '' }}
                </span>
              </button>
            </div>
          </el-scrollbar>
        </div>
      </el-card>

      <el-card class="wy-card" shadow="never">
        <div class="course-panel__header">
          <div>
            <div class="course-panel__title">{{ panelTitle }}</div>
            <div class="course-panel__desc">{{ currentCourseLabel }}</div>
          </div>
          <el-button v-if="isCreateMode" @click="cancelCreateCourse">取消新建</el-button>
        </div>

        <div v-if="isEmptyMode" class="course-panel__empty">
          <el-empty description="当前标签暂无课程">
            <el-button v-if="activeStatusTab === 'DRAFT'" type="primary" @click="startCreateCourse">新增课程</el-button>
          </el-empty>
        </div>

        <template v-else>
        <el-form label-position="top" :disabled="isFormLocked">
          <div v-if="currentLockTip" class="course-lock-tip">
            <div class="course-lock-tip__icon">!</div>
            <div>
              <div class="course-lock-tip__title">当前课程暂不可修改</div>
              <div class="course-lock-tip__desc">{{ currentLockTip }}</div>
            </div>
          </div>
          <div v-if="validation.show" class="course-form-tip">
            <div class="course-form-tip__icon">!</div>
            <div>
              <div class="course-form-tip__title">还有必填信息未完成</div>
              <div class="course-form-tip__desc">请先补全 {{ validationSummary.join('、') }}，再执行{{ saveButtonText }}。</div>
            </div>
          </div>
          <el-row :gutter="16">
            <el-col :span="24">
              <el-form-item label="课程标题" :error="validation.errors.title">
                <el-input v-model="form.title" placeholder="例如：30 天口语表达陪练计划" @input="validation.errors.title = ''; validation.show = !!validationSummary.value.length" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="课程分类" :error="validation.errors.categoryId">
                <el-select v-model="form.categoryId" style="width:100%" @change="validation.errors.categoryId = ''; validation.show = !!validationSummary.value.length">
                  <el-option v-for="category in workspaceStore.categories" :key="category.id" :label="category.name" :value="category.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="课程封面（阿里 OSS）" :error="validation.errors.coverUrl">
                <div class="cover-uploader">
                  <input ref="coverFileInput" class="cover-file-input" type="file" accept="image/*" @change="handleCoverSelected" />
                  <div class="cover-preview" :class="{ 'cover-preview--empty': !form.coverUrl }">
                    <img v-if="form.coverUrl" :src="form.coverUrl" alt="课程封面" class="cover-preview__image" />
                    <div v-else class="cover-preview__empty">
                      <div class="cover-preview__empty-title">上传课程封面图</div>
                      <div class="cover-preview__empty-desc">支持 JPG、PNG、WEBP、GIF，上传后自动保存到阿里 OSS</div>
                    </div>
                    <div v-if="coverUpload.uploading" class="cover-preview__mask">
                      <div class="cover-preview__progress">{{ coverUpload.progress }}%</div>
                      <div class="cover-preview__progress-text">正在上传到阿里 OSS</div>
                    </div>
                  </div>
                  <div class="cover-actions">
                    <el-button type="primary" plain :loading="coverUpload.uploading" @click="openCoverPicker">{{ coverUploadText }}</el-button>
                    <span class="cover-actions__tip">{{ form.coverUrl ? '上传成功后会自动回填封面地址' : '请先上传封面图，再创建课程' }}</span>
                  </div>
                  <div v-if="coverUpload.fileName" class="cover-actions__meta">当前文件：{{ coverUpload.fileName }}</div>
                  <div v-if="coverUpload.error" class="cover-actions__error">{{ coverUpload.error }}</div>
                  <!-- <el-input :model-value="form.coverUrl" readonly placeholder="上传成功后会自动生成 OSS 地址" /> -->
                </div>
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="课程类型">
                <el-select v-model="form.courseType" style="width:100%">
                  <el-option :label="courseTypeLabelMap.SERIES" value="SERIES" />
                  <el-option :label="courseTypeLabelMap.CAMP" value="CAMP" />
                  <el-option :label="courseTypeLabelMap.LIVE" value="LIVE" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="内容形态">
                <el-select v-model="form.contentForm" style="width:100%">
                  <el-option label="VIDEO" value="VIDEO" />
                  <el-option label="AUDIO" value="AUDIO" />
                  <el-option label="TEXT" value="TEXT" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-if="isPaidCourse" :md="12" :span="24">
              <el-form-item label="价格（元）">
                <el-input-number v-model="form.priceYuan" :min="0" :step="0.01" :precision="2" style="width:100%" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="付费类型">
                <el-select v-model="form.payType" style="width:100%">
                  <el-option label="FREE" value="FREE" />
                  <el-option label="PAID" value="PAID" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-if="!isPaidCourse" :md="12" :span="24">
              <div class="price-free-tip">
                <div class="price-free-tip__title">当前为免费课程</div>
                <div class="price-free-tip__desc">付费类型切换为 `PAID` 后，才会显示价格填写项。</div>
              </div>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="开启试看">
                <el-switch v-model="form.trialEnabled" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="热门推荐">
                <el-switch v-model="form.hot" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>

        <div class="wy-toolbar" style="margin-top:10px">
          <el-button v-if="canSaveCourse" type="primary" :loading="state.saving" @click="saveCourse">{{ saveButtonText }}</el-button>
          <el-button v-if="canSubmitAudit" type="warning" :loading="state.auditLoading" @click="submitAudit">提交审核</el-button>
          <el-button v-if="canCreateLesson" @click="openLessonDialog">新增课时</el-button>
          <el-button v-if="isPublishedCourse" type="danger" plain :disabled="!canRequestOffShelf" :loading="state.auditLoading" @click="submitOffShelf">
            {{ isPendingOffShelf ? '停售审核中' : '申请停售' }}
          </el-button>
        </div>

        <el-alert style="margin-top:16px" :title="currentCourseLabel" type="info" :closable="false" show-icon />

        <div style="margin-top:18px;display:grid;gap:12px">
          <el-card
            v-for="lesson in workspaceStore.currentCourse?.lessons || []"
            :key="lesson.id"
            shadow="hover"
            class="lesson-card"
            :class="{ 'lesson-card--expanded': isLessonExpanded(lesson.id) }"
          >
            <div class="lesson-card__top">
              <div
                class="lesson-card__summary"
                role="button"
                tabindex="0"
                @click="toggleLessonExpanded(lesson.id)"
                @keyup.enter="toggleLessonExpanded(lesson.id)"
                @keyup.space.prevent="toggleLessonExpanded(lesson.id)"
              >
                <div class="lesson-card__title-row">
                  <div class="lesson-card__title">{{ lesson.title }}</div>
                  <div class="lesson-card__toggle">
                    <span>{{ isLessonExpanded(lesson.id) ? '收起详情' : '查看详情' }}</span>
                    <span class="lesson-card__chevron" :class="{ 'lesson-card__chevron--open': isLessonExpanded(lesson.id) }">⌄</span>
                  </div>
                </div>
                <div class="lesson-card__meta">
                  {{ formatLessonType(lesson.lessonType) }} · 排序 {{ lesson.sort }} · {{ lesson.previewAvailable ? '启用' : '停用' }} · {{ lesson.isTrial ? '试看课时' : '正式课时' }}
                </div>
              </div>
              <div class="lesson-card__actions" @click.stop>
                <el-tag :type="lesson.previewAvailable ? 'success' : 'info'">{{ lesson.previewAvailable ? '启用中' : '停用中' }}</el-tag>
                <el-tag :type="lesson.isTrial ? 'warning' : 'info'">{{ lesson.isTrial ? '可试看' : '不试看' }}</el-tag>
                <div v-if="canCreateLesson" class="lesson-card__buttons">
                  <el-button link type="primary" @click="openEditLessonDialog(lesson)">编辑</el-button>
                  <el-button link type="danger" @click="deleteLesson(lesson)">删除</el-button>
                </div>
              </div>
            </div>
            <transition name="lesson-drawer">
              <div v-if="isLessonExpanded(lesson.id)" class="lesson-card__drawer">
                <div class="lesson-card__drawer-grid">
                  <div class="lesson-card__detail">
                    <span class="lesson-card__detail-label">课时类型</span>
                    <strong>{{ formatLessonType(lesson.lessonType) }}</strong>
                  </div>
                  <div class="lesson-card__detail">
                    <span class="lesson-card__detail-label">时长</span>
                    <strong>{{ formatLessonDuration(lesson.durationSec) }}</strong>
                  </div>
                  <div class="lesson-card__detail">
                    <span class="lesson-card__detail-label">状态</span>
                    <strong>{{ lesson.previewAvailable ? '已启用' : '已停用' }}</strong>
                  </div>
                  <div class="lesson-card__detail">
                    <span class="lesson-card__detail-label">试看</span>
                    <strong>{{ lesson.isTrial ? '允许试看' : '不允许试看' }}</strong>
                  </div>
                </div>

                <div v-if="lesson.vodVideoId" class="lesson-card__panel">
                  <div class="lesson-card__panel-label">阿里云 VOD 视频 ID</div>
                  <div class="lesson-card__panel-value">{{ lesson.vodVideoId }}</div>
                </div>

                <div v-if="lesson.mediaUrl" class="lesson-card__panel">
                  <div class="lesson-card__panel-label">音频地址</div>
                  <a class="lesson-card__panel-link" :href="lesson.mediaUrl" target="_blank" rel="noopener noreferrer">{{ lesson.mediaUrl }}</a>
                </div>

                <div v-if="lesson.externalUrl || lesson.externalRef" class="lesson-card__drawer-grid lesson-card__drawer-grid--wide">
                  <div v-if="lesson.externalPlatform" class="lesson-card__detail">
                    <span class="lesson-card__detail-label">外部平台</span>
                    <strong>{{ lesson.externalPlatform }}</strong>
                  </div>
                  <div v-if="lesson.externalRef" class="lesson-card__detail">
                    <span class="lesson-card__detail-label">引用 ID</span>
                    <strong>{{ lesson.externalRef }}</strong>
                  </div>
                  <div v-if="lesson.externalUrl" class="lesson-card__detail lesson-card__detail--span">
                    <span class="lesson-card__detail-label">外链地址</span>
                    <a class="lesson-card__panel-link" :href="lesson.externalUrl" target="_blank" rel="noopener noreferrer">{{ lesson.externalUrl }}</a>
                  </div>
                </div>

                <div v-if="lesson.contentHtml" class="lesson-card__content">
                  <div class="lesson-card__panel-label">{{ lesson.lessonType === 'TEXT' ? '图文内容' : '详情说明' }}</div>
                  <div class="lesson-card__content-body" v-html="lesson.contentHtml"></div>
                </div>

                <div v-if="!hasLessonDetails(lesson)" class="lesson-card__empty-drawer">
                  当前课时还没有配置更多详情内容。
                </div>
              </div>
            </transition>
          </el-card>
        </div>
        </template>
      </el-card>
    </div>

    <el-dialog v-model="lessonDialogVisible" :title="lessonDialogTitle" width="720px" destroy-on-close>
      <div class="lesson-dialog">
        <el-form label-position="top">
          <el-row :gutter="16">
            <el-col :span="24">
              <el-form-item label="课时标题" :error="lessonValidation.title">
                <el-input v-model="lessonForm.title" placeholder="例如：第 1 节 课程导学" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="课时类型">
                <el-select v-model="lessonForm.lessonType" style="width:100%">
                  <el-option label="视频课时" value="VIDEO" />
                  <el-option label="音频课时" value="AUDIO" />
                  <el-option label="图文课时" value="TEXT" />
                  <el-option label="直播课时" value="LIVE" />
                  <el-option label="外链视频" value="EXTERNAL_VIDEO" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="排序">
                <el-input-number v-model="lessonForm.sort" :min="0" style="width:100%" />
              </el-form-item>
            </el-col>
            <el-col v-if="isVideoLesson" :span="24">
              <el-form-item label="视频上传（阿里云 VOD）" :error="lessonValidation.media">
                <div class="lesson-video-uploader">
                  <input ref="lessonVideoFileInput" class="cover-file-input" type="file" accept="video/*" @change="handleLessonVideoSelected" />
                  <div class="lesson-video-box" :class="{ 'lesson-video-box--uploaded': lessonForm.vodVideoId }">
                    <div class="lesson-video-box__title">{{ lessonForm.vodVideoId ? '视频已上传到阿里云 VOD' : '上传视频课时文件' }}</div>
                    <div class="lesson-video-box__desc">
                      {{ lessonForm.vodVideoId ? `当前 VideoId：${lessonForm.vodVideoId}` : '选择视频后会先上传到阿里云 VOD，再保存课时。' }}
                    </div>
                    <div v-if="lessonVideoUpload.fileName" class="lesson-video-box__meta">文件：{{ lessonVideoUpload.fileName }}</div>
                    <div v-if="lessonVideoUpload.error" class="lesson-video-box__error">{{ lessonVideoUpload.error }}</div>
                    <el-progress v-if="lessonVideoUpload.uploading" :percentage="lessonVideoUpload.progress" :stroke-width="8" />
                    <div class="lesson-video-box__actions">
                      <el-button type="primary" :loading="lessonVideoUpload.uploading" @click="openLessonVideoPicker">{{ lessonVideoUploadText }}</el-button>
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-col>
            <el-col v-if="isAudioLesson" :span="24">
              <el-form-item label="音频地址" :error="lessonValidation.media">
                <el-input v-model="lessonForm.mediaUrl" placeholder="https://..." />
              </el-form-item>
            </el-col>
            <el-col v-if="isTextLesson" :span="24">
              <el-form-item label="图文内容" :error="lessonValidation.contentHtml">
                <el-input v-model="lessonForm.contentHtml" type="textarea" :rows="8" placeholder="<p>请输入图文课时内容</p>" />
              </el-form-item>
            </el-col>
            <el-col v-if="isExternalVideoLesson" :md="12" :span="24">
              <el-form-item label="外部平台">
                <el-select v-model="lessonForm.externalPlatform" style="width:100%">
                  <el-option label="BILIBILI" value="BILIBILI" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-if="isExternalVideoLesson" :md="12" :span="24">
              <el-form-item label="外部引用 ID">
                <el-input v-model="lessonForm.externalRef" placeholder="可选，例如 BV 号" />
              </el-form-item>
            </el-col>
            <el-col v-if="isExternalVideoLesson" :span="24">
              <el-form-item label="外链视频地址" :error="lessonValidation.externalUrl">
                <el-input v-model="lessonForm.externalUrl" placeholder="https://..." />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="时长（秒）">
                <el-input-number v-model="lessonForm.durationSec" :min="0" style="width:100%" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="启用状态">
                <el-switch v-model="lessonForm.status" :active-value="1" :inactive-value="0" />
              </el-form-item>
            </el-col>
            <el-col :md="12" :span="24">
              <el-form-item label="允许试看">
                <el-switch v-model="lessonForm.trial" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
      </div>
      <template #footer>
        <div class="lesson-dialog__footer">
          <el-button @click="closeLessonDialog">取消</el-button>
          <el-button type="primary" :loading="state.lessonLoading" @click="saveLesson">{{ lessonSubmitText }}</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="auditConfirmVisible" title="提交审核确认" width="440px" destroy-on-close>
      <div class="confirm-dialog">
        <div class="confirm-dialog__icon confirm-dialog__icon--warning">!</div>
        <div>
          <div class="confirm-dialog__title">提交后课程将进入待审核</div>
          <div class="confirm-dialog__desc">提交审核后课程将锁定编辑，需等待后台管理员审核通过后才会重新上架展示。</div>
        </div>
      </div>
      <el-alert
        v-if="workspaceStore.currentCourse?.hasDeletedLearnedLessons"
        style="margin-top:16px"
        type="warning"
        :closable="false"
        show-icon
        title="注意删除的课时有学生学习过"
        :description="workspaceStore.currentCourse?.deletedLearnedLessonTitles?.length
          ? `涉及课时：${workspaceStore.currentCourse.deletedLearnedLessonTitles.join('、')}。提交后后台审核页会看到这条提醒，由管理员判断是否通过。`
          : '提交后后台审核页会看到这条提醒，由管理员判断是否通过。'"
      />
      <template #footer>
        <div class="lesson-dialog__footer">
          <el-button @click="closeAuditConfirm">取消</el-button>
          <el-button type="warning" :loading="state.auditLoading" @click="confirmSubmitAudit">确认提交</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="trialLessonPromptVisible"
      width="520px"
      destroy-on-close
      align-center
      class="trial-prompt-dialog"
    >
      <div class="trial-prompt">
        <div class="trial-prompt__badge">试看提醒</div>
        <div class="trial-prompt__hero">
          <div class="trial-prompt__icon">
            <span>!</span>
          </div>
          <div>
            <h3 class="trial-prompt__title">还不能提交审核</h3>
            <p class="trial-prompt__desc">当前课程已经开启试看，但还没有配置可试看课时。</p>
          </div>
        </div>

        <div class="trial-prompt__panel">
          <div class="trial-prompt__panel-title">请先完成这一步</div>
          <div class="trial-prompt__panel-text">新增至少 1 个课时，并在课时编辑中打开“允许试看”，然后再提交审核。</div>
        </div>

        <div class="trial-prompt__tips">
          <div class="trial-prompt__tip">
            <strong>为什么会提示这个？</strong>
            <span>学员在未购买时只能试看被标记为“可试看”的课时，课程开启试看后至少需要配置一节试看内容。</span>
          </div>
          <div class="trial-prompt__tip">
            <strong>怎么处理最快？</strong>
            <span>点击下方“去新增试看课时”，新建课时后把“允许试看”开关打开即可。</span>
          </div>
        </div>
      </div>
      <template #footer>
        <div class="trial-prompt__footer">
          <el-button @click="closeTrialLessonPrompt">稍后处理</el-button>
          <el-button type="warning" @click="openTrialLessonDialog">去新增试看课时</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="offShelfConfirmVisible" title="申请停售确认" width="480px" destroy-on-close>
      <div class="confirm-dialog">
        <div class="confirm-dialog__icon confirm-dialog__icon--danger">!</div>
        <div>
          <div class="confirm-dialog__title">确认提交课程停售申请？</div>
          <div class="confirm-dialog__desc">申请提交后，课程暂时仍保持售卖状态，但会锁定修改入口。后台审核通过后，课程会进入停售中，并自动生成编辑版。</div>
        </div>
      </div>
      <el-input
        v-model="offShelfForm.reason"
        style="margin-top:16px"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="可选：填写本次申请停售的原因，方便后台审核。"
      />
      <template #footer>
        <div class="lesson-dialog__footer">
          <el-button @click="closeOffShelfConfirm">取消</el-button>
          <el-button type="danger" :loading="state.auditLoading" @click="confirmSubmitOffShelf">确认申请</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog :model-value="!!pendingDeleteLesson" title="删除课时确认" width="440px" destroy-on-close @close="closeDeleteConfirm">
      <div class="confirm-dialog">
        <div class="confirm-dialog__icon confirm-dialog__icon--danger">x</div>
        <div>
          <div class="confirm-dialog__title">确认删除这个课时？</div>
          <div class="confirm-dialog__desc">课时「{{ pendingDeleteLesson?.title || '' }}」删除后将从当前课程中移除。</div>
        </div>
      </div>
      <el-alert
        style="margin-top:16px"
        type="warning"
        :closable="false"
        show-icon
        title="删除后仍可提交审核"
        description="如果该课时已有学生学习记录，课程仍可提交审核，但后台审核时会提示“注意删除的课时有学生学习过”，由管理员判断。"
      />
      <template #footer>
        <div class="lesson-dialog__footer">
          <el-button @click="closeDeleteConfirm">取消</el-button>
          <el-button type="danger" :loading="state.lessonLoading" @click="confirmDeleteLesson">确认删除</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.course-layout {
  display: grid;
  gap: 16px;
  grid-template-columns: 320px minmax(0, 1fr);
}

.course-side {
  min-height: 760px;
}

.course-tabs {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.course-tab {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 12px;
  padding: 10px 12px;
  cursor: pointer;
  color: #475569;
}

.course-tab strong {
  color: #0f172a;
  font-size: 16px;
}

.course-tab.active {
  border-color: #c2882a;
  background: #fff8eb;
}

.course-search {
  margin: 14px 0;
}

.course-side__list {
  display: grid;
  gap: 10px;
}

.course-side__empty {
  border: 1px dashed #dbe3ef;
  border-radius: 14px;
  padding: 20px 14px;
  text-align: center;
  color: #94a3b8;
  background: #f8fafc;
}

.course-side__item {
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 14px;
  padding: 14px;
  text-align: left;
  cursor: pointer;
}

.course-side__item.active {
  border-color: #c2882a;
  background: #fff8eb;
}

.course-side__item strong {
  display: block;
  color: #0f172a;
}

.course-side__item span {
  display: block;
  margin-top: 6px;
  color: #64748b;
}

.course-panel__header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
  margin-bottom: 18px;
}

.course-panel__title {
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
}

.course-panel__desc {
  margin-top: 6px;
  color: #64748b;
}

.course-panel__empty {
  min-height: 620px;
  display: grid;
  place-items: center;
}

.course-lock-tip {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  margin-bottom: 18px;
  padding: 14px 16px;
  border: 1px solid #f5c2c7;
  border-radius: 16px;
  background: linear-gradient(135deg, #fff5f5 0%, #fff7ed 100%);
}

.course-lock-tip__icon {
  width: 28px;
  height: 28px;
  border-radius: 999px;
  background: #dc2626;
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 16px;
  font-weight: 700;
  flex: 0 0 auto;
}

.course-lock-tip__title {
  color: #991b1b;
  font-size: 15px;
  font-weight: 700;
}

.course-lock-tip__desc {
  margin-top: 4px;
  color: #b45309;
  line-height: 1.6;
}

.course-form-tip {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  margin-bottom: 18px;
  padding: 14px 16px;
  border: 1px solid #f3c98b;
  border-radius: 16px;
  background: linear-gradient(135deg, #fff7ed 0%, #fffbeb 100%);
  box-shadow: 0 10px 24px rgba(245, 158, 11, 0.12);
}

.course-form-tip__icon {
  width: 28px;
  height: 28px;
  border-radius: 999px;
  background: #f59e0b;
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 16px;
  font-weight: 700;
  flex: 0 0 auto;
}

.course-form-tip__title {
  color: #9a3412;
  font-size: 15px;
  font-weight: 700;
}

.course-form-tip__desc {
  margin-top: 4px;
  color: #c2410c;
  line-height: 1.6;
}

.cover-uploader {
  display: grid;
  gap: 12px;
}

.cover-file-input {
  display: none;
}

.cover-preview {
  position: relative;
  min-height: 220px;
  border-radius: 18px;
  overflow: hidden;
  border: 1px solid #dbe3ef;
  background:
    radial-gradient(circle at top left, rgba(59, 130, 246, 0.12), transparent 42%),
    linear-gradient(135deg, #f8fbff 0%, #eef4ff 100%);
}

.cover-preview--empty {
  border-style: dashed;
}

.cover-preview__image {
  display: block;
  width: 100%;
  height: 220px;
  object-fit: cover;
}

.cover-preview__empty {
  min-height: 220px;
  display: grid;
  place-items: center;
  text-align: center;
  padding: 24px;
}

.cover-preview__empty-title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
}

.cover-preview__empty-desc {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.7;
}

.cover-preview__mask {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(15, 23, 42, 0.58);
  color: #fff;
  text-align: center;
}

.cover-preview__progress {
  font-size: 34px;
  font-weight: 700;
}

.cover-preview__progress-text {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.82);
}

.cover-actions {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}

.cover-actions__tip {
  color: #64748b;
}

.cover-actions__meta {
  color: #475569;
  font-size: 13px;
}

.cover-actions__error {
  color: #dc2626;
  font-size: 13px;
  font-weight: 600;
}

.lesson-dialog {
  padding-top: 6px;
}

.lesson-dialog__footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.confirm-dialog {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  padding: 6px 2px 4px;
}

.confirm-dialog__icon {
  width: 42px;
  height: 42px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  font-size: 18px;
  font-weight: 800;
  flex: 0 0 auto;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.5);
}

.confirm-dialog__icon--warning {
  color: #b45309;
  background: linear-gradient(135deg, #fef3c7 0%, #fde68a 100%);
}

.confirm-dialog__icon--danger {
  color: #b91c1c;
  background: linear-gradient(135deg, #fee2e2 0%, #fecaca 100%);
}

.confirm-dialog__title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 700;
}

.confirm-dialog__desc {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.7;
}

:deep(.trial-prompt-dialog .el-dialog) {
  overflow: hidden;
  border: 1px solid rgba(251, 191, 36, 0.28);
  border-radius: 24px;
  background:
    radial-gradient(circle at top right, rgba(251, 191, 36, 0.18), transparent 30%),
    radial-gradient(circle at left bottom, rgba(249, 115, 22, 0.12), transparent 28%),
    linear-gradient(180deg, #fffdf7 0%, #ffffff 100%);
  box-shadow: 0 30px 70px rgba(15, 23, 42, 0.16);
}

:deep(.trial-prompt-dialog .el-dialog__header) {
  display: none;
}

:deep(.trial-prompt-dialog .el-dialog__body) {
  padding: 0;
}

:deep(.trial-prompt-dialog .el-dialog__footer) {
  padding: 0;
}

.trial-prompt {
  padding: 26px 26px 0;
}

.trial-prompt__badge {
  display: inline-flex;
  align-items: center;
  height: 30px;
  padding: 0 12px;
  border: 1px solid rgba(245, 158, 11, 0.24);
  border-radius: 999px;
  background: rgba(255, 247, 237, 0.92);
  color: #b45309;
  font-size: 13px;
  font-weight: 700;
}

.trial-prompt__hero {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  margin-top: 18px;
}

.trial-prompt__icon {
  position: relative;
  width: 64px;
  height: 64px;
  border-radius: 22px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #fbbf24 0%, #fb923c 100%);
  color: #fff;
  font-size: 30px;
  font-weight: 800;
  box-shadow: 0 18px 30px rgba(245, 158, 11, 0.28);
  flex: 0 0 auto;
}

.trial-prompt__title {
  margin: 4px 0 0;
  color: #0f172a;
  font-size: 24px;
  font-weight: 800;
  line-height: 1.3;
}

.trial-prompt__desc {
  margin: 10px 0 0;
  color: #64748b;
  font-size: 15px;
  line-height: 1.8;
}

.trial-prompt__panel {
  margin-top: 22px;
  padding: 18px 18px 16px;
  border: 1px solid rgba(251, 191, 36, 0.2);
  border-radius: 18px;
  background: linear-gradient(135deg, rgba(255, 247, 237, 0.95) 0%, rgba(255, 251, 235, 0.98) 100%);
}

.trial-prompt__panel-title {
  color: #9a3412;
  font-size: 15px;
  font-weight: 700;
}

.trial-prompt__panel-text {
  margin-top: 8px;
  color: #c2410c;
  line-height: 1.8;
}

.trial-prompt__tips {
  display: grid;
  gap: 12px;
  margin-top: 18px;
}

.trial-prompt__tip {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  border-radius: 16px;
  background: rgba(248, 250, 252, 0.84);
}

.trial-prompt__tip strong {
  color: #0f172a;
  font-size: 14px;
}

.trial-prompt__tip span {
  color: #64748b;
  line-height: 1.7;
}

.trial-prompt__footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding: 18px 26px 24px;
  margin-top: 22px;
  border-top: 1px solid rgba(226, 232, 240, 0.8);
  background: rgba(255, 255, 255, 0.72);
}

.lesson-card__actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  flex: 0 0 auto;
}

.lesson-card {
  border: 1px solid transparent;
  transition: border-color 0.22s ease, box-shadow 0.22s ease;
}

.lesson-card--expanded {
  border-color: rgba(194, 136, 42, 0.32);
  box-shadow: 0 18px 38px rgba(15, 23, 42, 0.06);
}

.lesson-card__top {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.lesson-card__summary {
  flex: 1 1 auto;
  min-width: 0;
  cursor: pointer;
  outline: none;
}

.lesson-card__summary:focus-visible {
  border-radius: 12px;
  box-shadow: 0 0 0 3px rgba(194, 136, 42, 0.22);
}

.lesson-card__title-row {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: flex-start;
}

.lesson-card__title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.6;
}

.lesson-card__toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #b45309;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.lesson-card__chevron {
  display: inline-block;
  font-size: 16px;
  line-height: 1;
  transition: transform 0.22s ease;
}

.lesson-card__chevron--open {
  transform: rotate(180deg);
}

.lesson-card__meta {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.7;
}

.lesson-card__buttons {
  display: flex;
  gap: 8px;
}

.lesson-card__drawer {
  display: grid;
  gap: 12px;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #e2e8f0;
}

.lesson-card__drawer-grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.lesson-card__drawer-grid--wide {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.lesson-card__detail {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  background: linear-gradient(135deg, #f8fafc 0%, #ffffff 100%);
}

.lesson-card__detail--span {
  grid-column: span 2;
}

.lesson-card__detail-label {
  color: #94a3b8;
  font-size: 12px;
  font-weight: 600;
}

.lesson-card__detail strong {
  color: #0f172a;
  line-height: 1.7;
  word-break: break-word;
}

.lesson-card__panel,
.lesson-card__content,
.lesson-card__empty-drawer {
  padding: 14px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  background:
    radial-gradient(circle at top right, rgba(59, 130, 246, 0.08), transparent 34%),
    linear-gradient(135deg, #ffffff 0%, #f8fafc 100%);
}

.lesson-card__panel-label {
  color: #475569;
  font-size: 13px;
  font-weight: 700;
}

.lesson-card__panel-value {
  margin-top: 8px;
  color: #0f172a;
  line-height: 1.7;
  word-break: break-all;
}

.lesson-card__panel-link {
  display: inline-block;
  margin-top: 8px;
  color: #2563eb;
  line-height: 1.7;
  word-break: break-all;
  text-decoration: none;
}

.lesson-card__panel-link:hover {
  text-decoration: underline;
}

.lesson-card__content-body {
  margin-top: 10px;
  color: #334155;
  line-height: 1.8;
  word-break: break-word;
}

:deep(.lesson-card__content-body p) {
  margin: 0 0 12px;
}

:deep(.lesson-card__content-body p:last-child) {
  margin-bottom: 0;
}

.lesson-card__empty-drawer {
  color: #64748b;
  line-height: 1.7;
}

.lesson-drawer-enter-active,
.lesson-drawer-leave-active {
  transition: all 0.22s ease;
}

.lesson-drawer-enter-from,
.lesson-drawer-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

.lesson-video-uploader {
  display: grid;
  gap: 12px;
}

.lesson-video-box {
  padding: 18px;
  border: 1px dashed #cbd5e1;
  border-radius: 16px;
  background:
    radial-gradient(circle at top right, rgba(251, 191, 36, 0.12), transparent 38%),
    linear-gradient(135deg, #f8fafc 0%, #f1f5f9 100%);
}

.lesson-video-box--uploaded {
  border-style: solid;
  border-color: #86efac;
  background:
    radial-gradient(circle at top right, rgba(34, 197, 94, 0.12), transparent 38%),
    linear-gradient(135deg, #f0fdf4 0%, #f7fee7 100%);
}

.lesson-video-box__title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 700;
}

.lesson-video-box__desc {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.7;
}

.lesson-video-box__meta {
  margin-top: 10px;
  color: #475569;
  font-size: 13px;
}

.lesson-video-box__error {
  margin-top: 10px;
  color: #dc2626;
  font-size: 13px;
  font-weight: 600;
}

.lesson-video-box__actions {
  margin-top: 14px;
}

.price-free-tip {
  min-height: 76px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 14px 16px;
  border: 1px dashed #cbd5e1;
  border-radius: 14px;
  background: #f8fafc;
}

.price-free-tip__title {
  color: #0f172a;
  font-size: 14px;
  font-weight: 700;
}

.price-free-tip__desc {
  margin-top: 6px;
  color: #64748b;
  line-height: 1.6;
}

@media (max-width: 1100px) {
  .course-layout {
    grid-template-columns: 1fr;
  }

  .lesson-card__drawer-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .lesson-card__top,
  .lesson-card__title-row {
    flex-direction: column;
  }

  .lesson-card__actions {
    width: 100%;
    align-items: flex-start;
  }

  .lesson-card__drawer-grid,
  .lesson-card__drawer-grid--wide {
    grid-template-columns: 1fr;
  }

  .lesson-card__detail--span {
    grid-column: auto;
  }
}
</style>
