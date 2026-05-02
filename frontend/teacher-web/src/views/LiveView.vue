<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'
import { useAuthStore } from '../stores/auth'
import { useRuntimeStore } from '../stores/runtime'

const workspaceStore = useWorkspaceStore()
const authStore = useAuthStore()
const runtimeStore = useRuntimeStore()
const coverFileInput = ref(null)
const filters = reactive({ liveStatus: '' })
const state = reactive({ mode: 'empty', text: '请先创建直播场次。', loading: false, submitting: false, actioning: false })
const rooms = ref([])
const createDialogVisible = ref(false)
const dialogMode = ref('create')
const editingRoomId = ref(null)
const activeConflictDialogVisible = ref(false)
const earlyStartDialogVisible = ref(false)
const pendingStartRoomId = ref(null)
const pendingEarlyStartRoom = ref(null)
const actionType = ref('')
const chatDialogVisible = ref(false)
const chatLoading = ref(false)
const chatLoadingMore = ref(false)
const chatSavingNotice = ref(false)
const chatManaging = ref(false)
const chatSending = ref(false)
const chatSocketConnected = ref(false)
const chatSocketConnecting = ref(false)
const chatRoom = ref(null)
const chatMessages = ref([])
const chatHasMore = ref(false)
const chatBeforeId = ref(0)
const chatMutes = ref([])
const chatNotice = reactive({ content: '' })
const chatInput = ref('')
let chatSocket = null
const coverUpload = reactive({
  uploading: false,
  progress: 0,
  error: '',
  fileName: '',
})
const createErrors = reactive({
  title: '',
  startTime: '',
  endTime: '',
})
const form = reactive({
  title: '',
  coverUrl: '',
  summary: '',
  accessType: 'PUBLIC',
  squareVisible: true,
  startTime: '',
  endTime: '',
})

const statusOptions = [
  { label: '全部状态', value: '' },
  { label: '未开始', value: 0 },
  { label: '直播中', value: 1 },
  { label: '已结束', value: 2 },
]

const livingRoom = computed(() => rooms.value.find((item) => item.liveStatus === 1) || null)
const editingRoom = computed(() => rooms.value.find((item) => item.id === editingRoomId.value) || null)
const isEditing = computed(() => dialogMode.value === 'edit')
const scheduleEditable = computed(() => !isEditing.value || editingRoom.value?.liveStatus === 0)
const dialogTitle = computed(() => (isEditing.value ? '编辑直播' : '创建直播'))
const submitButtonText = computed(() => (isEditing.value ? '保存修改' : '保存直播'))
const chatDialogTitle = computed(() => chatRoom.value ? `聊天管理 · ${chatRoom.value.title}` : '聊天管理')
const chatMuteMap = computed(() => new Map(chatMutes.value.map((item) => [item.userId, item])))
const chatRealtimeStatusText = computed(() => {
  if (chatSocketConnected.value) return '实时连接已建立，用户消息和管理动作会自动同步。'
  if (chatSocketConnecting.value) return '实时连接建立中...'
  return '当前为静态管理视图，实时连接未建立。'
})
const chatComposerHint = computed(() => {
  if (!chatRoom.value || chatRoom.value.liveStatus !== 1) {
    return '只有直播中才支持讲师发言。'
  }
  if (!chatSocketConnected.value) {
    return '实时连接未建立，仍可发送但不会立即看到推送状态。'
  }
  return `${chatInput.value.trim().length}/200`
})
const coverUploadText = computed(() => {
  if (coverUpload.uploading) return `上传中 ${coverUpload.progress}%`
  return form.coverUrl ? '重新上传封面' : '上传封面图'
})

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载直播场次...'
  try {
    const result = await workspaceStore.api().getLiveRooms(filters.liveStatus === '' ? undefined : Number(filters.liveStatus))
    rooms.value = sortRooms(result.list || [])
    state.mode = rooms.value.length ? 'normal' : 'empty'
    state.text = rooms.value.length ? `共 ${rooms.value.length} 场直播。` : '当前还没有直播场次。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

async function submitLiveForm() {
  if (state.submitting) {
    return
  }
  if (!validateCreateForm()) {
    return
  }
  state.submitting = true
  try {
    const payload = {
      title: form.title.trim(),
      coverUrl: form.coverUrl.trim() || null,
      summary: form.summary.trim() || null,
      accessType: form.accessType,
      squareVisible: form.squareVisible,
      startTime: form.startTime,
      endTime: form.endTime || null,
    }
    if (isEditing.value && editingRoomId.value) {
      await workspaceStore.api().updateLive(editingRoomId.value, payload)
      workspaceStore.setNotice('success', '直播信息已更新。')
    } else {
      await workspaceStore.api().createLive(payload)
      workspaceStore.setNotice('success', '直播场次已创建。')
    }
    requestCloseEditorDialog()
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.submitting = false
  }
}

async function startRoom(room) {
  if (livingRoom.value && livingRoom.value.id !== room.id) {
    pendingStartRoomId.value = room.id
    activeConflictDialogVisible.value = true
    return
  }
  if (isBeforeScheduledStart(room)) {
    pendingEarlyStartRoom.value = room
    earlyStartDialogVisible.value = true
    return
  }
  await performStartRoom(room.id)
}

async function performStartRoom(id) {
  if (state.actioning) {
    return
  }
  state.actioning = true
  actionType.value = 'start'
  try {
    await workspaceStore.api().startLive(id)
    workspaceStore.setNotice('success', '直播已开播。')
    closeEarlyStartDialog()
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.actioning = false
    actionType.value = ''
  }
}

async function stopRoom(id) {
  if (state.actioning) {
    return
  }
  state.actioning = true
  actionType.value = 'stop'
  try {
    await workspaceStore.api().stopLive(id)
    workspaceStore.setNotice('success', '直播已下播。')
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.actioning = false
    actionType.value = ''
  }
}

async function openChatDialog(room) {
  chatRoom.value = room
  chatDialogVisible.value = true
  await loadChatManager()
  connectChatSocket()
}

async function loadChatManager() {
  if (!chatRoom.value) {
    return
  }
  chatLoading.value = true
  chatMessages.value = []
  chatMutes.value = []
  chatHasMore.value = false
  chatBeforeId.value = 0
  chatNotice.content = ''
  chatInput.value = ''
  try {
    const [messagePage, notice, mutes] = await Promise.all([
      workspaceStore.api().getLiveChatMessages(chatRoom.value.id),
      workspaceStore.api().getLiveChatNotice(chatRoom.value.id),
      workspaceStore.api().getLiveChatMutes(chatRoom.value.id),
    ])
    chatMessages.value = messagePage.list || []
    chatHasMore.value = !!messagePage.hasMore
    chatBeforeId.value = messagePage.nextBeforeId || 0
    chatNotice.content = notice?.content || ''
    chatMutes.value = mutes?.list || []
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatLoading.value = false
  }
}

function connectChatSocket() {
  if (!chatRoom.value || !authStore.accessToken || chatSocketConnected.value || chatSocketConnecting.value) {
    return
  }

  disconnectChatSocket()

  const socketUrl = buildChatSocketUrl(chatRoom.value.id)
  if (!socketUrl) {
    workspaceStore.setNotice('error', '未生成可用的聊天实时连接地址。')
    return
  }

  chatSocketConnecting.value = true
  chatSocket = new WebSocket(socketUrl)

  chatSocket.onopen = () => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = true
  }

  chatSocket.onmessage = (event) => {
    handleChatSocketMessage(event.data)
  }

  chatSocket.onerror = () => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = false
  }

  chatSocket.onclose = () => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = false
    chatSocket = null
  }
}

function disconnectChatSocket() {
  if (chatSocket) {
    try {
      chatSocket.close()
    } catch {
      // ignore close error
    }
    chatSocket = null
  }
  chatSocketConnecting.value = false
  chatSocketConnected.value = false
}

function buildChatSocketUrl(roomId) {
  const baseUrl = (runtimeStore.baseUrl || '').trim()
  if (!baseUrl) {
    return ''
  }
  const wsBaseUrl = baseUrl.replace(/^http/i, (value) => value.toLowerCase() === 'https' ? 'wss' : 'ws')
  return `${wsBaseUrl}/ws/live-chat?token=${encodeURIComponent(authStore.accessToken)}&roomId=${roomId}`
}

function handleChatSocketMessage(rawData) {
  if (typeof rawData !== 'string') {
    return
  }

  try {
    const packet = JSON.parse(rawData)
    const event = packet?.event
    const data = packet?.data

    switch (event) {
      case 'chat.system':
        break
      case 'chat.message.created':
        if (data?.id) {
          upsertTeacherChatMessage(data)
        }
        break
      case 'chat.message.deleted':
        if (data?.messageId) {
          chatMessages.value = chatMessages.value.filter((item) => item.id !== Number(data.messageId))
        }
        break
      case 'chat.notice.updated':
        chatNotice.content = data?.content || ''
        break
      case 'chat.user.muted':
        if (data?.userId) {
          upsertTeacherMute(data)
        }
        break
      default:
        break
    }
  } catch (error) {
    console.error('teacher live chat websocket packet parse failed', error)
  }
}

function upsertTeacherChatMessage(message) {
  const nextMessage = {
    ...message,
    senderNickname: message.senderNickname || message.senderNicknameSnapshot || '用户',
  }
  const exists = chatMessages.value.some((item) => item.id === nextMessage.id)
  if (exists) {
    chatMessages.value = chatMessages.value.map((item) => item.id === nextMessage.id ? nextMessage : item)
    return
  }
  chatMessages.value = [nextMessage, ...chatMessages.value]
}

async function sendTeacherChatMessage() {
  if (!chatRoom.value || chatRoom.value.liveStatus !== 1 || chatSending.value) {
    return
  }
  const content = chatInput.value.trim()
  if (!content) {
    return
  }
  chatSending.value = true
  try {
    const message = await workspaceStore.api().sendLiveChatMessage(chatRoom.value.id, { content })
    upsertTeacherChatMessage(message)
    chatInput.value = ''
    workspaceStore.setNotice('success', '讲师发言已发送。')
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatSending.value = false
  }
}

function upsertTeacherMute(mute) {
  const nextMute = {
    ...mute,
  }
  const exists = chatMutes.value.some((item) => item.userId === nextMute.userId)
  if (exists) {
    chatMutes.value = chatMutes.value.map((item) => item.userId === nextMute.userId ? nextMute : item)
    return
  }
  chatMutes.value = [nextMute, ...chatMutes.value]
}

async function loadMoreChatMessages() {
  if (!chatRoom.value || !chatHasMore.value || !chatBeforeId.value || chatLoadingMore.value) {
    return
  }
  chatLoadingMore.value = true
  try {
    const response = await workspaceStore.api().getLiveChatMessages(chatRoom.value.id, chatBeforeId.value)
    chatMessages.value.push(...(response.list || []))
    chatHasMore.value = !!response.hasMore
    chatBeforeId.value = response.nextBeforeId || 0
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatLoadingMore.value = false
  }
}

async function saveChatNotice() {
  if (!chatRoom.value || chatSavingNotice.value) {
    return
  }
  chatSavingNotice.value = true
  try {
    const result = await workspaceStore.api().updateLiveChatNotice(chatRoom.value.id, { content: chatNotice.content.trim() })
    chatNotice.content = result.content || ''
    workspaceStore.setNotice('success', '直播间公告已更新。')
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatSavingNotice.value = false
  }
}

async function deleteChatMessage(message) {
  if (!chatRoom.value || chatManaging.value) {
    return
  }
  try {
    await ElMessageBox.confirm(`确认删除「${message.senderNickname}」发送的这条消息吗？`, '删除聊天消息', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  chatManaging.value = true
  try {
    await workspaceStore.api().deleteLiveChatMessage(chatRoom.value.id, message.id)
    chatMessages.value = chatMessages.value.filter((item) => item.id !== message.id)
    workspaceStore.setNotice('success', '聊天消息已删除。')
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatManaging.value = false
  }
}

async function muteChatUser(message) {
  if (!chatRoom.value || chatManaging.value) {
    return
  }
  chatManaging.value = true
  try {
    await workspaceStore.api().muteLiveChatUser(chatRoom.value.id, {
      userId: message.senderUserId,
      minutes: 30,
      reason: '讲师端聊天管理禁言',
    })
    await refreshChatMutes()
    workspaceStore.setNotice('success', `已禁言 ${message.senderNickname} 30 分钟。`)
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatManaging.value = false
  }
}

async function unmuteChatUser(userId) {
  if (!chatRoom.value || chatManaging.value) {
    return
  }
  chatManaging.value = true
  try {
    await workspaceStore.api().unmuteLiveChatUser(chatRoom.value.id, { userId })
    await refreshChatMutes()
    workspaceStore.setNotice('success', '用户禁言已解除。')
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    chatManaging.value = false
  }
}

async function refreshChatMutes() {
  if (!chatRoom.value) {
    return
  }
  const response = await workspaceStore.api().getLiveChatMutes(chatRoom.value.id)
  chatMutes.value = response?.list || []
}

function closeChatDialog() {
  disconnectChatSocket()
  chatDialogVisible.value = false
  chatRoom.value = null
  chatMessages.value = []
  chatMutes.value = []
  chatHasMore.value = false
  chatBeforeId.value = 0
  chatNotice.content = ''
  chatInput.value = ''
}

async function cancelPendingLive() {
  if (!pendingEarlyStartRoom.value || state.actioning) {
    return
  }
  state.actioning = true
  actionType.value = 'cancel'
  try {
    await workspaceStore.api().cancelLive(pendingEarlyStartRoom.value.id)
    workspaceStore.setNotice('success', '直播已取消。')
    closeEarlyStartDialog()
    await load()
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.actioning = false
    actionType.value = ''
  }
}

function resetForm() {
  form.title = ''
  form.coverUrl = ''
  form.summary = ''
  form.accessType = 'PUBLIC'
  form.squareVisible = true
  form.startTime = ''
  form.endTime = ''
  resetCoverUpload()
  resetCreateErrors()
}

function openCreateDialog() {
  dialogMode.value = 'create'
  editingRoomId.value = null
  resetForm()
  createDialogVisible.value = true
}

function openEditDialog(room) {
  dialogMode.value = 'edit'
  editingRoomId.value = room.id
  form.title = room.title || ''
  form.coverUrl = room.coverUrl || ''
  form.summary = room.summary || ''
  form.accessType = room.accessType || 'PUBLIC'
  form.squareVisible = !!room.squareVisible
  form.startTime = room.startTime || ''
  form.endTime = room.endTime || ''
  resetCoverUpload()
  resetCreateErrors()
  createDialogVisible.value = true
}

function requestCloseEditorDialog() {
  createDialogVisible.value = false
}

function closeEditorDialog() {
  dialogMode.value = 'create'
  editingRoomId.value = null
  resetForm()
}

function resetCoverUpload() {
  coverUpload.uploading = false
  coverUpload.progress = 0
  coverUpload.error = ''
  coverUpload.fileName = ''
}

function resetCreateErrors() {
  createErrors.title = ''
  createErrors.startTime = ''
  createErrors.endTime = ''
}

function validateTitleField() {
  createErrors.title = form.title.trim() ? '' : '请先填写直播标题。'
  return !createErrors.title
}

function validateTimeFields() {
  createErrors.startTime = ''
  createErrors.endTime = ''
  if (!scheduleEditable.value) {
    return true
  }
  if (!form.startTime) {
    createErrors.startTime = '请先选择开始时间。'
    return false
  }
  const start = new Date(form.startTime).getTime()
  if (Number.isNaN(start)) {
    createErrors.startTime = '开始时间格式不正确。'
    return false
  }
  if (start < Date.now()) {
    createErrors.startTime = '创建时间不能在当前时间之前。'
    return false
  }
  if (form.endTime) {
    const end = new Date(form.endTime).getTime()
    if (Number.isNaN(end)) {
      createErrors.endTime = '结束时间格式不正确。'
      return false
    }
    if (end <= start) {
      createErrors.endTime = '结束时间必须晚于开始时间。'
      return false
    }
  }
  const conflict = findTimeConflict()
  if (conflict) {
    createErrors.startTime = `直播时间与《${conflict.title}》重叠，请调整开播时间。`
    return false
  }
  return true
}

function handleTitleBlur() {
  validateTitleField()
}

function handleTitleInput() {
  if (createErrors.title) {
    validateTitleField()
  }
}

function handleStartTimeChange() {
  validateTimeFields()
}

function handleEndTimeChange() {
  validateTimeFields()
}

function openCoverPicker() {
  if (state.submitting || coverUpload.uploading) return
  coverFileInput.value?.click()
}

function clearCover() {
  if (state.submitting || coverUpload.uploading) return
  form.coverUrl = ''
  coverUpload.error = ''
  coverUpload.fileName = ''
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
      scene: 'live-cover',
      fileName: file.name || `live-cover-${Date.now()}.png`,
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
    workspaceStore.setNotice('success', '直播封面已上传到阿里 OSS。')
  } catch (error) {
    coverUpload.error = error.message || '直播封面上传失败'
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

function validateCreateForm() {
  const titleValid = validateTitleField()
  const timeValid = validateTimeFields()
  return titleValid && timeValid
}

function findTimeConflict() {
  if (!form.startTime) {
    return null
  }
  const start = new Date(form.startTime).getTime()
  const end = form.endTime ? new Date(form.endTime).getTime() : start + 2 * 60 * 60 * 1000
  return rooms.value.find((item) => {
    if (isEditing.value && item.id === editingRoomId.value) {
      return false
    }
    if (item.liveStatus === 2) {
      return false
    }
    const itemStart = new Date(item.startTime).getTime()
    const itemEnd = item.endTime ? new Date(item.endTime).getTime() : itemStart + 2 * 60 * 60 * 1000
    return start < itemEnd && end > itemStart
  }) || null
}

function sortRooms(list) {
  return [...list].sort((a, b) => {
    const statusDiff = statusRank(a.liveStatus) - statusRank(b.liveStatus)
    if (statusDiff !== 0) {
      return statusDiff
    }

    if (a.liveStatus === 0) {
      return toTime(b.startTime) - toTime(a.startTime)
    }

    if (a.liveStatus === 1) {
      return toTime(b.actualStartTime || b.updatedAt) - toTime(a.actualStartTime || a.updatedAt)
    }

    return toTime(b.startTime) - toTime(a.startTime)
  })
}

function statusRank(status) {
  if (status === 0) return 0
  if (status === 1) return 1
  return 2
}

function toTime(value) {
  if (!value) {
    return 0
  }
  const time = new Date(value).getTime()
  return Number.isNaN(time) ? 0 : time
}

function isBeforeScheduledStart(room) {
  const startAt = toTime(room?.startTime)
  return room?.liveStatus === 0 && startAt > Date.now()
}

function statusText(value) {
  return ['未开始', '直播中', '已结束'][value] || '未知状态'
}

function accessTypeLabel(value) {
  return value === 'TEACHER_MEMBER' ? '会员直播' : '公开直播'
}

function formatEndDateLabel(row) {
  const value = row?.actualEndTime || row?.endTime || row?.updatedAt
  if (!value) {
    return ''
  }
  const text = String(value)
  return `结束在${text.slice(0, 10)}`
}

function isMutedUser(userId) {
  return chatMuteMap.value.has(userId)
}

function mutedUserLabel(userId) {
  const record = chatMuteMap.value.get(userId)
  if (!record) {
    return ''
  }
  return `禁言至 ${String(record.mutedUntil || '').replace('T', ' ').slice(0, 16)}`
}

function isTeacherChatMessage(message) {
  return !!chatRoom.value && message.senderUserId === chatRoom.value.teacherId
}

function closeActiveConflictDialog() {
  activeConflictDialogVisible.value = false
  pendingStartRoomId.value = null
}

function closeEarlyStartDialog() {
  earlyStartDialogVisible.value = false
  pendingEarlyStartRoom.value = null
}

async function confirmEarlyStart() {
  if (!pendingEarlyStartRoom.value) {
    return
  }
  await performStartRoom(pendingEarlyStartRoom.value.id)
}

onMounted(load)
onBeforeUnmount(() => {
  disconnectChatSocket()
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">直播管理</h1>
        <p class="wy-page__desc">独立维护公开直播与会员直播。公开直播所有人可看但只推送给关注者或会员，会员直播仅该讲师会员可见可预约。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" @click="openCreateDialog">创建直播</el-button>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <el-alert title="同一讲师同一时间只能有 1 场直播处于“直播中”，开播新场次前请先下播当前直播。" type="warning" :closable="false" show-icon style="margin-bottom: 16px" />
      <el-alert v-if="livingRoom" :title="`当前直播中：${livingRoom.title}。若要开启其他直播，请先下播当前场次。`" type="info" :closable="false" show-icon style="margin-bottom: 16px" />
      <div class="wy-form-inline">
        <el-select v-model="filters.liveStatus" placeholder="直播状态" clearable style="width: 180px">
          <el-option v-for="item in statusOptions" :key="String(item.value)" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" :loading="state.loading" @click="load">查询直播</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table :data="rooms" border>
        <el-table-column label="直播标题" min-width="260">
          <template #default="{ row }">
            <div class="live-main">
              <div class="live-main__title">{{ row.title }}</div>
              <div class="live-main__meta">{{ row.summary || '未填写直播简介' }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="权限" width="140">
          <template #default="{ row }">
            <el-tag :type="row.accessType === 'TEACHER_MEMBER' ? 'warning' : 'success'">{{ accessTypeLabel(row.accessType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="row.liveStatus === 1 ? 'danger' : row.liveStatus === 2 ? 'info' : 'primary'">{{ statusText(row.liveStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="广场展示" width="120">
          <template #default="{ row }">{{ row.squareVisible ? '展示' : '隐藏' }}</template>
        </el-table-column>
        <el-table-column label="开始时间" min-width="180">
          <template #default="{ row }">
            <div class="live-time-cell">
              <div class="live-time-cell__start">{{ row.startTime }}</div>
              <div v-if="row.liveStatus === 2 && formatEndDateLabel(row)" class="live-time-cell__end">
                {{ formatEndDateLabel(row) }}
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="预约数" width="100">
          <template #default="{ row }">{{ row.reservationCount }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="260" fixed="right">
          <template #default="{ row }">
            <div class="live-actions">
              <el-button type="primary" link @click="openEditDialog(row)">编辑</el-button>
              <el-button type="warning" link @click="openChatDialog(row)">聊天管理</el-button>
              <el-button v-if="row.liveStatus === 0" type="success" link @click="startRoom(row)">开播</el-button>
              <el-button v-if="row.liveStatus === 1" type="danger" link @click="stopRoom(row.id)">下播</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="createDialogVisible" :title="dialogTitle" width="640px" @closed="closeEditorDialog">
      <el-form label-width="100px">
        <el-form-item label="直播标题" :error="createErrors.title">
          <el-input v-model="form.title" maxlength="120" show-word-limit @input="handleTitleInput" @blur="handleTitleBlur" />
        </el-form-item>
        <el-form-item label="直播封面">
          <div class="cover-uploader">
            <input ref="coverFileInput" class="cover-file-input" type="file" accept="image/*" @change="handleCoverSelected" />
            <div class="cover-preview" :class="{ 'cover-preview--empty': !form.coverUrl }">
              <img v-if="form.coverUrl" :src="form.coverUrl" alt="直播封面" class="cover-preview__image" />
              <div v-else class="cover-preview__empty">
                <div>
                  <div class="cover-preview__empty-title">上传直播封面</div>
                  <div class="cover-preview__empty-desc">建议使用横版清晰图片，上传后会自动回填 OSS 地址。</div>
                </div>
              </div>
              <div v-if="coverUpload.uploading" class="cover-preview__mask">
                <div>
                  <div class="cover-preview__progress">{{ coverUpload.progress }}%</div>
                  <div class="cover-preview__progress-text">正在上传到阿里 OSS</div>
                </div>
              </div>
            </div>
            <div class="cover-actions">
              <el-button type="primary" plain :loading="coverUpload.uploading" @click="openCoverPicker">{{ coverUploadText }}</el-button>
              <el-button v-if="form.coverUrl" plain @click="clearCover">清空封面</el-button>
              <div class="cover-actions__tip">封面为可选项，不上传也可以创建直播。</div>
              <div v-if="coverUpload.fileName" class="cover-actions__meta">当前文件：{{ coverUpload.fileName }}</div>
              <div v-if="coverUpload.error" class="cover-actions__error">{{ coverUpload.error }}</div>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="直播简介">
          <el-input v-model="form.summary" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-alert
          v-if="isEditing && !scheduleEditable"
          title="当前场次已开始或已结束，此时仅支持修改标题、封面、简介和广场展示。直播权限与时间不可修改。"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 18px"
        />
        <el-form-item label="直播权限">
          <el-radio-group v-model="form.accessType" :disabled="!scheduleEditable">
            <el-radio label="PUBLIC">公开直播</el-radio>
            <el-radio label="TEACHER_MEMBER">会员直播</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="广场展示">
          <el-switch v-model="form.squareVisible" />
        </el-form-item>
        <el-form-item label="开始时间" :error="createErrors.startTime">
          <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="选择开始时间" style="width: 100%" :disabled="!scheduleEditable" @change="handleStartTimeChange" />
        </el-form-item>
        <el-form-item label="结束时间" :error="createErrors.endTime">
          <el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="可选" style="width: 100%" :disabled="!scheduleEditable" @change="handleEndTimeChange" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="requestCloseEditorDialog">取消</el-button>
        <el-button type="primary" :loading="state.submitting" @click="submitLiveForm">{{ submitButtonText }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="activeConflictDialogVisible" width="460px" align-center>
      <div class="confirm-dialog">
        <div class="confirm-dialog__icon confirm-dialog__icon--warning">!</div>
        <div class="confirm-dialog__body">
          <div class="confirm-dialog__title">不能同时开两场直播</div>
          <div class="confirm-dialog__desc">
            当前正在直播的是「{{ livingRoom?.title || '直播中场次' }}」，请先下播当前直播，再开启新的直播场次。
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="closeActiveConflictDialog">我知道了</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="earlyStartDialogVisible" width="500px" align-center>
      <div class="confirm-dialog">
        <div class="confirm-dialog__icon confirm-dialog__icon--warning">!</div>
        <div class="confirm-dialog__body">
          <div class="confirm-dialog__title">未到开播时间</div>
          <div class="confirm-dialog__desc">
            当前时间还未到「{{ pendingEarlyStartRoom?.title || '该直播' }}」的计划开播时间
            <strong>{{ pendingEarlyStartRoom?.startTime || '--' }}</strong>
            ，是否提前开播？
          </div>
        </div>
      </div>
      <template #footer>
        <el-button :disabled="state.actioning" @click="closeEarlyStartDialog">关闭窗口</el-button>
        <el-button type="danger" plain :loading="actionType === 'cancel'" :disabled="state.actioning && actionType !== 'cancel'" @click="cancelPendingLive">取消直播</el-button>
        <el-button type="primary" :loading="actionType === 'start'" :disabled="state.actioning && actionType !== 'start'" @click="confirmEarlyStart">提前开播</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="chatDialogVisible" :title="chatDialogTitle" width="960px" @closed="closeChatDialog">
      <div v-loading="chatLoading" class="chat-manage">
        <div class="chat-manage__hero">
          <div>
            <div class="chat-manage__hero-title">{{ chatRoom?.title || '当前直播' }}</div>
            <div class="chat-manage__hero-desc">{{ chatRealtimeStatusText }}</div>
          </div>
          <div class="chat-manage__hero-tags">
            <div class="chat-manage__hero-tag" :class="`chat-manage__hero-tag--${chatRoom?.liveStatus ?? 0}`">
              {{ chatRoom ? statusText(chatRoom.liveStatus) : '未知状态' }}
            </div>
            <div class="chat-manage__hero-tag">{{ chatRoom ? accessTypeLabel(chatRoom.accessType) : '直播' }}</div>
          </div>
        </div>

        <div class="chat-manage__grid">
          <div class="chat-manage__main">
            <div class="chat-manage__section">
              <div class="chat-manage__head">
                <div class="chat-manage__title">直播间公告</div>
                <div class="chat-manage__desc">更新后将作为聊天室顶部公告展示，后续会通过 WebSocket 同步给在线用户。</div>
              </div>
              <el-input v-model="chatNotice.content" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="输入直播间公告" />
              <div class="chat-manage__actions">
                <el-button type="primary" :loading="chatSavingNotice" @click="saveChatNotice">保存公告</el-button>
              </div>
            </div>

            <div class="chat-manage__section">
              <div class="chat-manage__head">
                <div class="chat-manage__title">讲师发言</div>
                <div class="chat-manage__desc">{{ chatComposerHint }}</div>
              </div>
              <div class="teacher-compose">
                <el-input
                  v-model="chatInput"
                  placeholder="以讲师身份发送一条消息..."
                  maxlength="200"
                  clearable
                  @keyup.enter="sendTeacherChatMessage"
                />
                <el-button type="primary" :loading="chatSending" :disabled="!chatInput.trim() || !chatRoom || chatRoom.liveStatus !== 1" @click="sendTeacherChatMessage">
                  {{ chatSending ? '发送中' : '发送消息' }}
                </el-button>
              </div>
            </div>

            <div class="chat-manage__section chat-manage__section--messages">
              <div class="chat-manage__head">
                <div class="chat-manage__title">最近聊天消息</div>
                <div class="chat-manage__desc">这里会实时收到房间里的新消息，也支持继续向前加载历史。</div>
              </div>
              <div class="chat-manage__actions">
                <el-button v-if="chatHasMore" plain :loading="chatLoadingMore" @click="loadMoreChatMessages">加载更早消息</el-button>
              </div>
              <div v-if="chatMessages.length" class="chat-message-list chat-message-list--console">
                <div
                  v-for="message in chatMessages"
                  :key="message.id"
                  class="chat-message-item"
                  :class="{ 'chat-message-item--teacher': isTeacherChatMessage(message) }"
                >
                  <div class="chat-message-item__main">
                    <div class="chat-message-item__meta">
                      <span class="chat-message-item__name">{{ message.senderNickname }}</span>
                      <span v-if="isTeacherChatMessage(message)" class="chat-chip chat-chip--teacher">讲师</span>
                      <span class="chat-message-item__time">用户 ID {{ message.senderUserId }} · {{ String(message.createdAt || '').replace('T', ' ').slice(0, 16) }}</span>
                    </div>
                    <div class="chat-message-item__content">{{ message.content }}</div>
                    <div v-if="isMutedUser(message.senderUserId)" class="chat-message-item__tip">{{ mutedUserLabel(message.senderUserId) }}</div>
                  </div>
                  <div class="chat-message-item__ops">
                    <el-button type="danger" link :disabled="chatManaging" @click="deleteChatMessage(message)">删除</el-button>
                    <el-button
                      v-if="!isTeacherChatMessage(message) && !isMutedUser(message.senderUserId)"
                      type="warning"
                      link
                      :disabled="chatManaging"
                      @click="muteChatUser(message)"
                    >
                      禁言 30 分钟
                    </el-button>
                    <el-button
                      v-else-if="!isTeacherChatMessage(message) && isMutedUser(message.senderUserId)"
                      type="primary"
                      link
                      :disabled="chatManaging"
                      @click="unmuteChatUser(message.senderUserId)"
                    >
                      解除禁言
                    </el-button>
                  </div>
                </div>
              </div>
              <div v-else class="chat-manage__empty">当前还没有聊天消息。</div>
            </div>
          </div>

          <div class="chat-manage__side">
            <div class="chat-manage__section">
              <div class="chat-manage__head">
                <div class="chat-manage__title">当前禁言列表</div>
                <div class="chat-manage__desc">这里展示当前房间仍在生效中的禁言记录。</div>
              </div>
              <div v-if="chatMutes.length" class="mute-list">
                <div v-for="item in chatMutes" :key="`${item.roomId}-${item.userId}`" class="mute-item">
                  <div class="mute-item__main">
                    <div class="mute-item__title">用户 ID {{ item.userId }}</div>
                    <div class="mute-item__meta">{{ mutedUserLabel(item.userId) }}{{ item.reason ? ` · ${item.reason}` : '' }}</div>
                  </div>
                  <el-button type="primary" link :disabled="chatManaging" @click="unmuteChatUser(item.userId)">解除禁言</el-button>
                </div>
              </div>
              <div v-else class="chat-manage__empty">当前没有生效中的禁言记录。</div>
            </div>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.live-main {
  display: grid;
  gap: 6px;
}

.live-main__title {
  font-weight: 700;
}

.live-main__meta {
  color: #64748b;
  line-height: 1.6;
}

.live-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.live-time-cell {
  display: grid;
  gap: 6px;
}

.live-time-cell__start {
  color: #334155;
}

.live-time-cell__end {
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.5;
}

.cover-uploader {
  width: 100%;
  display: grid;
  gap: 12px;
}

.cover-file-input {
  display: none;
}

.cover-preview {
  position: relative;
  min-height: 180px;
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
  height: 180px;
  object-fit: cover;
}

.cover-preview__empty {
  min-height: 180px;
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

.confirm-dialog {
  display: flex;
  gap: 18px;
  align-items: flex-start;
}

.confirm-dialog__icon {
  display: flex;
  width: 52px;
  height: 52px;
  align-items: center;
  justify-content: center;
  border-radius: 16px;
  font-size: 26px;
  font-weight: 800;
  flex-shrink: 0;
}

.confirm-dialog__icon--warning {
  color: #b45309;
  background: rgba(245, 158, 11, 0.14);
}

.confirm-dialog__body {
  display: grid;
  gap: 10px;
}

.confirm-dialog__title {
  color: #0f172a;
  font-size: 20px;
  font-weight: 700;
  line-height: 1.4;
}

.confirm-dialog__desc {
  color: #64748b;
  line-height: 1.7;
}

.chat-manage {
  display: grid;
  gap: 18px;
}

.chat-manage__hero,
.chat-manage__hero-tags,
.teacher-compose {
  display: flex;
}

.chat-manage__hero {
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 20px 24px;
  border-radius: 20px;
  background:
    radial-gradient(circle at top right, rgba(96, 165, 250, 0.18), transparent 26%),
    linear-gradient(135deg, #0f172a 0%, #1e293b 100%);
  color: #fff;
}

.chat-manage__hero-title {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.3;
}

.chat-manage__hero-desc {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.72);
  line-height: 1.7;
}

.chat-manage__hero-tags {
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.chat-manage__hero-tag {
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
}

.chat-manage__hero-tag--1 {
  background: rgba(34, 197, 94, 0.18);
  color: #bbf7d0;
}

.chat-manage__hero-tag--2 {
  background: rgba(148, 163, 184, 0.18);
  color: #cbd5e1;
}

.chat-manage__grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 18px;
}

.chat-manage__main,
.chat-manage__side {
  display: grid;
  gap: 18px;
}

.chat-manage__section {
  display: grid;
  gap: 14px;
  padding: 18px;
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
}

.chat-manage__head {
  display: grid;
  gap: 6px;
}

.chat-manage__title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 700;
}

.chat-manage__desc,
.chat-manage__empty,
.mute-item__meta,
.chat-message-item__time,
.chat-message-item__tip {
  color: #64748b;
  font-size: 13px;
  line-height: 1.7;
}

.chat-manage__section--messages {
  min-height: 480px;
}

.chat-manage__actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.teacher-compose {
  gap: 12px;
  align-items: center;
}

.teacher-compose :deep(.el-input) {
  flex: 1;
}

.mute-list,
.chat-message-list {
  display: grid;
  gap: 12px;
}

.chat-message-list--console {
  max-height: 560px;
  overflow: auto;
  padding-right: 4px;
}

.mute-item,
.chat-message-item {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
  padding: 14px 16px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e5edf6;
}

.chat-message-item--teacher {
  border-color: rgba(59, 130, 246, 0.22);
  background: linear-gradient(180deg, rgba(239, 246, 255, 0.92), #ffffff 100%);
}

.mute-item__main,
.chat-message-item__main {
  min-width: 0;
  flex: 1;
}

.mute-item__title,
.chat-message-item__name {
  color: #0f172a;
  font-weight: 700;
}

.chat-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.chat-chip--teacher {
  background: rgba(37, 99, 235, 0.12);
  color: #2563eb;
}

.chat-message-item__meta {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.chat-message-item__content {
  margin-top: 8px;
  color: #334155;
  line-height: 1.7;
  word-break: break-word;
}

.chat-message-item__tip {
  margin-top: 8px;
  color: #b45309;
}

.chat-message-item__ops {
  display: grid;
  gap: 8px;
  justify-items: end;
  flex-shrink: 0;
}

@media (max-width: 1120px) {
  .chat-manage__grid {
    grid-template-columns: 1fr;
  }
}
</style>
