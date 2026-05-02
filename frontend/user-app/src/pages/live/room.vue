<template>
  <view class="live-page">
    <view class="page-shell">
      <StatePanel
        v-if="loading"
        tone="loading"
        title="正在进入直播间"
        description="直播状态、进入权限和播放地址正在同步。"
      />

      <StatePanel v-else-if="errorMsg" tone="error" title="直播间加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadRoom">重新加载</button>
          <button class="secondary-btn" @tap="goSquare">返回直播广场</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="!room"
        tone="empty"
        title="直播间不存在"
        description="当前链接没有匹配到直播场次，请从直播广场或讲师分享页重新进入。"
      >
        <template #actions>
          <button class="secondary-btn" @tap="goSquare">返回直播广场</button>
        </template>
      </StatePanel>

      <view v-else class="fade-up">
        <view class="live-topline">
          <view class="live-topline__main">
            <view class="live-topline__title">{{ room.title }}</view>
            <view class="live-anchor">
              <image v-if="room.teacherAvatar" class="live-anchor__avatar" :src="room.teacherAvatar" mode="aspectFill" />
              <view v-else class="live-anchor__avatar live-anchor__avatar--fallback">{{ buildAvatarText(room.teacherName || '讲师') }}</view>
              <view class="live-anchor__meta">
                <view class="live-anchor__name">{{ room.teacherName || '讲师' }}</view>
                <view class="live-anchor__sub">{{ accessText }}</view>
              </view>
              <button
                v-if="showFollowButton"
                class="live-anchor__follow"
                :disabled="followLoading"
                @tap="followTeacher"
              >
                {{ followLoading ? '关注中' : '+ 关注' }}
              </button>
            </view>
          </view>
          <view class="live-topline__actions">
            <button
              v-if="room.canReserve && room.liveStatus === 0 && !room.reserved"
              class="secondary-btn compact-btn"
              :disabled="reserveLoading"
              @tap="reserveRoom"
            >
              {{ reserveLoading ? '预约中' : '预约直播' }}
            </button>
            <button v-if="room.courseId" class="ghost-btn compact-btn" @tap="openCourse">
              查看课程
            </button>
            <button class="ghost-btn compact-btn" :disabled="refreshing" @tap="loadRoom">
              {{ refreshing ? '刷新中' : '刷新状态' }}
            </button>
          </view>
        </view>

        <view v-if="room.liveStatus === 0" class="state-section">
          <StatePanel :tone="room.canEnter ? 'empty' : 'error'" :title="upcomingTitle" :description="countdownText">
            <template #actions>
              <button v-if="!room.canEnter && room.accessType === 'TEACHER_MEMBER'" class="secondary-btn" @tap="showMemberHint">
                会员说明
              </button>
              <button class="ghost-btn" @tap="goSquare">返回直播广场</button>
            </template>
          </StatePanel>
        </view>

        <view v-else-if="room.liveStatus === 1" class="state-section">
          <StatePanel
            v-if="!room.canEnter"
            tone="error"
            title="当前直播仅限满足权限的用户进入"
            :description="liveAccessDeniedText"
          >
            <template #actions>
              <button v-if="room.accessType === 'TEACHER_MEMBER'" class="secondary-btn" @tap="showMemberHint">会员说明</button>
              <button class="ghost-btn" @tap="goSquare">返回直播广场</button>
            </template>
          </StatePanel>

          <StatePanel
            v-else-if="!playableLiveUrl"
            tone="empty"
            title="直播已开播，但暂未配置真实播放地址"
            :description="liveStreamMissingText"
          >
            <template #actions>
              <button class="primary-btn" :disabled="refreshing" @tap="loadRoom">重新同步</button>
            </template>
          </StatePanel>

          <view v-else class="studio-shell">
            <view class="studio-player">
              <video
                class="player-video player-video--studio"
                :src="playableLiveUrl"
                controls
                autoplay
                object-fit="contain"
                show-center-play-btn
              />
              <view class="studio-overlay">
                <view class="studio-live-dot"></view>
                <view class="studio-overlay__text">直播中 · {{ viewerCount }} 人观看</view>
              </view>
              <button class="studio-open-btn" @tap="openPlaybackUrl(playableLiveUrl, '直播流地址')">打开源地址</button>
            </view>

            <view class="studio-chat">
              <view class="studio-tabs">
                <button
                  v-for="tab in chatTabs"
                  :key="tab.value"
                  class="studio-tab"
                  :class="{ 'studio-tab--active': chatTab === tab.value }"
                  @tap="switchChatTab(tab.value)"
                >
                  {{ tab.label }}
                </button>
              </view>

              <view v-if="chatNotice?.content" class="chat-notice chat-notice--studio">
                <view class="chat-notice__label">房间公告</view>
                <view class="chat-notice__content">{{ chatNotice.content }}</view>
              </view>

              <view class="studio-status">
                <view class="studio-status__main">{{ chatSectionDesc }}</view>
                <view v-if="chatError" class="studio-status__error">{{ chatError }}</view>
              </view>

              <scroll-view
                class="studio-message-scroll"
                scroll-y
                :scroll-into-view="chatScrollIntoView"
                enhanced
                show-scrollbar="false"
              >
                <view class="studio-message-scroll__inner">
                  <button
                    v-if="chatHasMore"
                    class="ghost-btn compact-btn chat-more-btn"
                    :disabled="chatLoadingMore"
                    @tap="loadMoreChatMessages"
                  >
                    {{ chatLoadingMore ? '加载中' : '查看更早消息' }}
                  </button>

                  <view v-if="chatLoading" class="chat-state">正在加载聊天记录...</view>
                  <view v-else-if="!activeChatMessages.length" class="chat-state">{{ chatEmptyText }}</view>
                  <view v-else class="studio-message-list">
                    <view
                      v-for="message in activeChatMessages"
                      :key="message.id"
                      :id="`chat-message-${message.id}`"
                      class="studio-message-row"
                      :class="{
                        'studio-message-row--teacher': isTeacherMessage(message),
                        'studio-message-row--self': isSelfMessage(message),
                      }"
                    >
                      <view class="studio-avatar" :class="{ 'studio-avatar--teacher': isTeacherMessage(message) }">
                        {{ buildAvatarText(message.senderNickname) }}
                      </view>
                      <view class="studio-bubble-wrap">
                        <view class="studio-message-meta">
                          <text class="studio-message-name">{{ message.senderNickname }}</text>
                          <text v-if="isTeacherMessage(message)" class="studio-badge studio-badge--teacher">讲师</text>
                          <text v-else-if="isSelfMessage(message)" class="studio-badge studio-badge--self">我</text>
                          <text v-if="chatTab === 'qa' && isQuestionMessage(message)" class="studio-badge studio-badge--qa">提问</text>
                          <text class="studio-message-time">{{ formatTime(message.createdAt) }}</text>
                        </view>
                        <view class="studio-bubble" :class="{ 'studio-bubble--teacher': isTeacherMessage(message) }">
                          {{ message.content }}
                        </view>
                      </view>
                    </view>
                  </view>
                  <view id="chat-bottom-anchor" class="chat-bottom-anchor"></view>
                </view>
              </scroll-view>

              <view class="studio-compose" :class="{ 'studio-compose--disabled': !canSendChat }">
                <input
                  v-model="chatInput"
                  class="studio-compose__input"
                  maxlength="200"
                  :placeholder="canSendChat ? '我来说几句...' : '仅直播中支持发言'"
                  :disabled="!canSendChat || chatSending"
                  confirm-type="send"
                  @confirm="sendChatMessage"
                />
                <view class="studio-compose__right">
                  <text class="studio-compose__hint">{{ chatHintText }}</text>
                  <button
                    class="studio-compose__send"
                    :class="{ 'studio-compose__send--disabled': !canSendChat || chatSending || !chatInput.trim() }"
                    :disabled="!canSendChat || chatSending || !chatInput.trim()"
                    @tap="sendChatMessage"
                  >
                    {{ chatSending ? '发送中' : '发送' }}
                  </button>
                </view>
              </view>
            </view>
          </view>
        </view>

        <view v-else class="state-section">
          <StatePanel
            v-if="!replayUrl"
            tone="empty"
            title="直播已结束，暂未生成真实回放地址"
            :description="replayMissingText"
          >
            <template #actions>
              <button class="secondary-btn" @tap="goSquare">返回直播广场</button>
            </template>
          </StatePanel>

          <view v-else class="replay-card">
            <view class="section-head">
              <view>
                <view class="section-title">直播回放</view>
                <view class="section-desc">{{ replayReadyText }}</view>
              </view>
            </view>

            <video
              v-if="canInlineReplay"
              class="player-video"
              :src="replayUrl"
              controls
              object-fit="contain"
              show-center-play-btn
            />

            <view v-else class="replay-url-box">
              <view class="replay-url-title">回放地址已配置</view>
              <view class="replay-url-value">当前地址不支持页内直接播放，可点击下方按钮继续打开。</view>
            </view>

            <view class="player-helper-row">
              <button class="primary-btn compact-btn" @tap="openPlaybackUrl(replayUrl, '回放地址')">打开回放</button>
            </view>
          </view>
        </view>

        <view v-if="canShowChatPanel && room.liveStatus !== 1" class="chat-card">
          <view class="section-head">
            <view>
              <view class="section-title">直播聊天室</view>
              <view class="section-desc">{{ chatSectionDesc }}</view>
            </view>
          </view>

          <view v-if="chatNotice?.content" class="chat-notice">
            <view class="chat-notice__label">房间公告</view>
            <view class="chat-notice__content">{{ chatNotice.content }}</view>
          </view>

          <view class="chat-history">
            <button v-if="chatHasMore" class="ghost-btn compact-btn chat-more-btn" :disabled="chatLoadingMore" @tap="loadMoreChatMessages">
              {{ chatLoadingMore ? '加载中' : '查看更早消息' }}
            </button>

            <view v-if="chatLoading" class="chat-state">正在加载聊天记录...</view>
            <view v-else-if="chatError" class="chat-state chat-state--error">{{ chatError }}</view>
            <view v-else-if="!activeChatMessages.length" class="chat-state">{{ chatEmptyText }}</view>
            <view v-else class="chat-list">
              <view v-for="message in activeChatMessages" :key="message.id" class="chat-item" :class="{ 'chat-item--teacher': isTeacherMessage(message) }">
                <view class="chat-item__meta">
                  <view class="chat-item__meta-main">
                    <text class="chat-item__name">{{ message.senderNickname }}</text>
                    <text v-if="isTeacherMessage(message)" class="studio-badge studio-badge--teacher">讲师</text>
                  </view>
                  <text class="chat-item__time">{{ formatTime(message.createdAt) }}</text>
                </view>
                <view class="chat-item__content">{{ message.content }}</view>
              </view>
            </view>
          </view>

          <view class="chat-compose">
            <textarea
              v-model="chatInput"
              class="chat-compose__input"
              maxlength="200"
              placeholder="输入聊天内容，按发送发布到公屏"
              :disabled="!canSendChat || chatSending"
            />
            <view class="chat-compose__foot">
              <view class="chat-compose__hint">{{ chatHintText }}</view>
              <button class="primary-btn compact-btn" :disabled="!canSendChat || chatSending || !chatInput.trim()" @tap="sendChatMessage">
                {{ chatSending ? '发送中' : '发送' }}
              </button>
            </view>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { resolveApiBaseUrl } from '@/utils/url'
import { ApiError } from '@/api/http'
import { getLiveChatMessages, getLiveChatNotice, getLiveRoom, reserveLiveRoom, sendLiveChatMessage } from '@/api/live'
import { toggleFollow } from '@/api/interaction'
import StatePanel from '@/components/ui/StatePanel.vue'
import { useAuthStore } from '@/stores/auth'
import type { LiveChatMessage, LiveChatNotice, LiveRoom } from '@/types/api'

const authStore = useAuthStore()
const roomId = ref(0)
const loading = ref(true)
const refreshing = ref(false)
const reserveLoading = ref(false)
const errorMsg = ref('')
const room = ref<LiveRoom | null>(null)
const chatMessages = ref<LiveChatMessage[]>([])
const chatNotice = ref<LiveChatNotice | null>(null)
const chatLoading = ref(false)
const chatLoadingMore = ref(false)
const chatSending = ref(false)
const chatError = ref('')
const chatInput = ref('')
const chatHasMore = ref(false)
const chatBeforeId = ref(0)
const chatTab = ref<'teacher' | 'discussion' | 'qa'>('discussion')
const chatScrollIntoView = ref('')
const followLoading = ref(false)
const viewerCount = ref(0)

const chatTabs = [
  { label: '讲师区', value: 'teacher' },
  { label: '讨论区', value: 'discussion' },
  { label: '问答区', value: 'qa' },
] as const

const chatSocketConnected = ref(false)
const chatSocketConnecting = ref(false)
let chatSocketTask: UniApp.SocketTask | null = null

onUnload(() => {
  disconnectChatSocket()
})

const statusText = computed(() => {
  if (!room.value) {
    return ''
  }
  return ['未开始', '直播中', '已结束'][room.value.liveStatus] || '未知状态'
})

const accessText = computed(() => {
  if (!room.value) {
    return ''
  }
  return room.value.accessType === 'TEACHER_MEMBER' ? '会员直播' : '公开直播'
})

const summaryText = computed(() => {
  if (!room.value) {
    return ''
  }
  return room.value.accessType === 'TEACHER_MEMBER'
    ? '仅该讲师会员可观看，开播前支持会员预约提醒。'
    : '公开直播对所有用户开放，开播后可直接进入。'
})

const timeText = computed(() => {
  if (!room.value) {
    return ''
  }
  return `${formatTime(room.value.startTime)} - ${room.value.endTime ? formatTime(room.value.endTime) : '待定'}`
})

const upcomingTitle = computed(() => {
  if (!room.value) {
    return '直播尚未开始'
  }
  if (room.value.accessType === 'TEACHER_MEMBER' && !room.value.canEnter) {
    return '直播尚未开始，且当前账号还不具备观看权限'
  }
  return '直播尚未开始'
})

const countdownText = computed(() => {
  if (!room.value) {
    return ''
  }
  const start = new Date(room.value.startTime).getTime()
  const diff = Math.max(0, start - Date.now())
  const prefix = diff <= 0 ? '计划开播时间已到，请等待讲师正式开播。' : `距离计划开播约 ${Math.ceil(diff / 60000)} 分钟。`
  if (room.value.accessType === 'TEACHER_MEMBER' && !room.value.canEnter) {
    return `${prefix} 当前场次仅限该讲师会员进入。`
  }
  if (room.value.reserved) {
    return `${prefix} 你已预约这场直播，开播后可直接返回本页进入。`
  }
  if (room.value.canReserve) {
    return `${prefix} 你可以先预约，开播后通过消息中心或直播广场进入。`
  }
  return `${prefix} 开播后可直接进入直播间。`
})

const liveAccessDeniedText = computed(() => {
  if (!room.value) {
    return ''
  }
  if (room.value.accessType === 'TEACHER_MEMBER') {
    return '当前直播正在进行中，但该场次仅限该讲师会员观看。满足会员条件后刷新本页即可进入。'
  }
  return '当前直播暂不可进入，请稍后刷新状态重试。'
})

const playableLiveUrl = computed(() => normalizeMediaUrl(room.value?.playUrl))
const replayUrl = computed(() => normalizeMediaUrl(room.value?.replayUrl))
const canInlineReplay = computed(() => isInlineMediaUrl(replayUrl.value))

const liveStreamMissingText = computed(() => {
  if (!room.value) {
    return ''
  }
  return `房间状态已经是“直播中”，但当前房间还没有可用的真实播放地址。${room.value.playUrl ? ` 当前字段值为：${room.value.playUrl}` : ''}`
})

const liveStreamReadyText = computed(() => room.value?.playUrl
  ? '当前房间已返回真实播放地址，播放器直接使用房间数据渲染。'
  : '')

const replayMissingText = computed(() => {
  if (!room.value) {
    return ''
  }
  return `直播已结束，但当前房间还没有可用的真实回放地址。${room.value.replayUrl ? ` 当前字段值为：${room.value.replayUrl}` : ''}`
})

const replayReadyText = computed(() => '当前回放入口直接来自房间真实回放地址。')
const canShowChatPanel = computed(() => !!room.value && room.value.canEnter && authStore.isLoggedIn)
const canSendChat = computed(() => !!room.value && room.value.canEnter && room.value.liveStatus === 1)
const showFollowButton = computed(() => !!room.value && room.value.teacherId !== authStore.profile?.id && !room.value.viewerFollowing)
const chatDisplayMessages = computed(() => [...chatMessages.value].reverse())
const activeChatMessages = computed(() => {
  const source = chatDisplayMessages.value
  if (chatTab.value === 'teacher') {
    return source.filter((message) => isTeacherMessage(message))
  }
  if (chatTab.value === 'qa') {
    return source.filter((message) => isQuestionMessage(message))
  }
  return source
})
const chatEmptyText = computed(() => {
  if (chatTab.value === 'teacher') {
    return '讲师发言会集中显示在这里。'
  }
  if (chatTab.value === 'qa') {
    return '暂时还没有提问消息。'
  }
  return '当前还没有聊天消息。'
})
const chatSectionDesc = computed(() => {
  if (!room.value) {
    return ''
  }
  const realtimeText = room.value.liveStatus === 1
    ? (chatSocketConnected.value ? '实时连接已建立。' : chatSocketConnecting.value ? '实时连接建立中...' : '实时连接未建立。')
    : '当前场次不在直播中。'

  if (room.value.liveStatus === 1) {
    return `已进入直播间，可查看历史消息并参与当前公屏讨论。${realtimeText}`
  }
  return `当前场次不在直播中，可查看历史聊天记录。${realtimeText}`
})
const chatHintText = computed(() => {
  if (!room.value) {
    return ''
  }
  if (room.value.liveStatus !== 1) {
    return '仅直播中支持发言，当前只能查看历史消息。'
  }
  if (!chatSocketConnected.value) {
    return '实时连接未建立'
  }
  return `${chatInput.value.trim().length}/200`
})

onLoad(async (query) => {
  if (!authStore.isLoggedIn) {
    uni.navigateTo({ url: '/pages/login/index' })
    return
  }
  roomId.value = Number(query?.id || 0)
  if (!roomId.value) {
    errorMsg.value = '缺少直播场次编号。'
    loading.value = false
    return
  }
  await loadRoom()
})

async function loadRoom() {
  if (!roomId.value) {
    return
  }
  const firstLoad = !room.value
  loading.value = firstLoad
  refreshing.value = !firstLoad
  errorMsg.value = ''
  try {
    room.value = await getLiveRoom(roomId.value)
    viewerCount.value = room.value.liveStatus === 1 ? 1 : 0
    await loadChatSection()
  } catch (error) {
    console.error('live room load failed', error)
    room.value = null
    disconnectChatSocket()
    resetChatState()
    errorMsg.value = error instanceof ApiError ? error.message : '直播间加载失败'
  } finally {
    loading.value = false
    refreshing.value = false
  }

  try {
    ensureChatSocketState()
  } catch (error) {
    console.error('live chat websocket init failed', error)
    chatError.value = error instanceof Error ? error.message : '实时连接初始化失败'
  }
}

async function reserveRoom() {
  if (!room.value || reserveLoading.value) {
    return
  }
  if (!authStore.isLoggedIn) {
    uni.navigateTo({ url: '/pages/login/index' })
    return
  }
  reserveLoading.value = true
  try {
    await reserveLiveRoom(room.value.id)
    uni.showToast({ title: '预约成功', icon: 'success' })
    await loadRoom()
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '预约失败',
      icon: 'none',
    })
  } finally {
    reserveLoading.value = false
  }
}

async function followTeacher() {
  if (!room.value || followLoading.value) {
    return
  }
  followLoading.value = true
  try {
    const result = await toggleFollow(room.value.teacherId)
    room.value.viewerFollowing = result.active
    uni.showToast({
      title: result.active ? '已关注主播' : '已取消关注',
      icon: 'success',
    })
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '关注失败',
      icon: 'none',
    })
  } finally {
    followLoading.value = false
  }
}

function openCourse() {
  if (!room.value?.courseId) {
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${room.value.courseId}` })
}

function openPlaybackUrl(url: string, title: string) {
  if (!url) {
    return
  }
  // #ifdef H5
  window.open(url, '_blank', 'noopener,noreferrer')
  return
  // #endif

  uni.setClipboardData({
    data: url,
    success: () => {
      uni.showModal({
        title,
        content: '当前端已复制地址，请在可访问该链接的浏览器中打开。',
        showCancel: false,
      })
    },
  })
}

function showMemberHint() {
  uni.showModal({
    title: '会员直播说明',
    content: '该场直播仅限该讲师会员观看。当前项目的会员判定依赖该讲师课程权益和账号状态。',
    showCancel: false,
  })
}

function ensureChatSocketState() {
  if (!room.value || !authStore.isLoggedIn || !room.value.canEnter || room.value.liveStatus !== 1) {
    disconnectChatSocket()
    return
  }
  connectChatSocket()
}

function connectChatSocket() {
  if (!room.value || !authStore.accessToken) {
    return
  }
  if (chatSocketConnected.value || chatSocketConnecting.value) {
    return
  }

  disconnectChatSocket()

  const socketUrl = buildChatSocketUrl(room.value.id)
  if (!socketUrl) {
    chatError.value = '未生成可用的实时连接地址'
    return
  }

  chatSocketConnecting.value = true
  try {
    chatSocketTask = uni.connectSocket({
      url: socketUrl,
      success() {},
      fail(error) {
        console.error('connect socket failed', error)
      },
    })
  } catch (error) {
    chatSocketConnecting.value = false
    chatSocketConnected.value = false
    chatError.value = error instanceof Error ? error.message : '实时连接发起失败'
    throw error
  }

  chatSocketTask.onOpen(() => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = true
    chatError.value = ''
  })

  chatSocketTask.onMessage((result) => {
    handleChatSocketMessage(result.data)
  })

  chatSocketTask.onClose(() => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = false
    chatSocketTask = null
  })

  chatSocketTask.onError((error) => {
    chatSocketConnecting.value = false
    chatSocketConnected.value = false
    chatError.value = typeof error?.errMsg === 'string' && error.errMsg ? error.errMsg : '实时连接失败'
  })
}

function disconnectChatSocket() {
  if (chatSocketTask) {
    try {
      chatSocketTask.close({})
    } catch {
      // ignore close error
    }
    chatSocketTask = null
  }
  chatSocketConnecting.value = false
  chatSocketConnected.value = false
}

function buildChatSocketUrl(currentRoomId: number) {
  let baseUrl = resolveApiBaseUrl()

  // #ifdef H5
  if (!baseUrl && typeof window !== 'undefined') {
    baseUrl = `${window.location.protocol}//${window.location.hostname}:8080`
  }
  // #endif

  if (!baseUrl) {
    return ''
  }

  const wsBaseUrl = baseUrl.replace(/^http/i, (value) => value.toLowerCase() === 'https' ? 'wss' : 'ws')
  return `${wsBaseUrl}/ws/live-chat?token=${encodeURIComponent(authStore.accessToken)}&roomId=${currentRoomId}`
}

function handleChatSocketMessage(rawData: unknown) {
  if (typeof rawData !== 'string') {
    return
  }

  try {
    const packet = JSON.parse(rawData)
    const event = packet?.event
    const data = packet?.data

    switch (event) {
      case 'chat.system':
        if (data?.message) {
          uni.showToast({
            title: String(data.message),
            icon: 'none',
          })
        }
        break
      case 'chat.message.created':
        if (data?.id) {
          upsertChatMessage(data)
          scrollChatToBottom()
        }
        break
      case 'chat.room.viewer-count':
        if (typeof data?.viewerCount === 'number') {
          viewerCount.value = data.viewerCount
        }
        break
      case 'chat.message.deleted':
        if (data?.messageId) {
          removeChatMessageById(Number(data.messageId))
        }
        break
      case 'chat.notice.updated':
        chatNotice.value = data || null
        break
      case 'chat.user.muted':
        if (data?.userId && authStore.profile?.id === Number(data.userId)) {
          uni.showToast({
            title: '你已被禁言',
            icon: 'none',
          })
        }
        break
      default:
        break
    }
  } catch {
    // ignore invalid packet
  }
}

function upsertChatMessage(message: LiveChatMessage) {
  const exists = chatMessages.value.some((item) => item.id === message.id)
  if (exists) {
    chatMessages.value = chatMessages.value.map((item) => item.id === message.id ? message : item)
    return
  }
  chatMessages.value = [message, ...chatMessages.value]
}

function removeChatMessageById(messageId: number) {
  chatMessages.value = chatMessages.value.filter((item) => item.id !== messageId)
}

async function loadChatSection() {
  resetChatState()
  if (!room.value?.canEnter || !authStore.isLoggedIn) {
    return
  }
  chatLoading.value = true
  try {
    const [messagePage, notice] = await Promise.all([
      getLiveChatMessages(room.value.id),
      getLiveChatNotice(room.value.id),
    ])
    chatMessages.value = messagePage.list || []
    chatHasMore.value = messagePage.hasMore
    chatBeforeId.value = messagePage.nextBeforeId || 0
    chatNotice.value = notice
    scrollChatToBottom()
  } catch (error) {
    chatError.value = error instanceof ApiError ? error.message : '聊天记录加载失败'
  } finally {
    chatLoading.value = false
  }
}

async function loadMoreChatMessages() {
  if (!room.value || !chatHasMore.value || !chatBeforeId.value || chatLoadingMore.value) {
    return
  }
  chatLoadingMore.value = true
  try {
    const response = await getLiveChatMessages(room.value.id, chatBeforeId.value)
    chatMessages.value = [...chatMessages.value, ...(response.list || [])]
    chatHasMore.value = response.hasMore
    chatBeforeId.value = response.nextBeforeId || 0
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '加载更多失败',
      icon: 'none',
    })
  } finally {
    chatLoadingMore.value = false
  }
}

async function sendChatMessage() {
  if (!room.value || !canSendChat.value || chatSending.value) {
    return
  }
  const content = chatInput.value.trim()
  if (!content) {
    uni.showToast({ title: '请输入聊天内容', icon: 'none' })
    return
  }
  chatSending.value = true
  try {
    const message = await sendLiveChatMessage(room.value.id, { content })
    upsertChatMessage(message)
    chatInput.value = ''
    scrollChatToBottom()
    uni.showToast({ title: '发送成功', icon: 'success' })
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '发送失败',
      icon: 'none',
    })
  } finally {
    chatSending.value = false
  }
}

function resetChatState() {
  chatMessages.value = []
  chatNotice.value = null
  chatLoading.value = false
  chatLoadingMore.value = false
  chatSending.value = false
  chatError.value = ''
  chatInput.value = ''
  chatHasMore.value = false
  chatBeforeId.value = 0
  chatTab.value = 'discussion'
  chatScrollIntoView.value = ''
  viewerCount.value = room.value?.liveStatus === 1 ? 1 : 0
}

function switchChatTab(value: 'teacher' | 'discussion' | 'qa') {
  chatTab.value = value
  scrollChatToBottom()
}

function isTeacherMessage(message: LiveChatMessage) {
  return !!room.value && message.senderUserId === room.value.teacherId
}

function isSelfMessage(message: LiveChatMessage) {
  return authStore.profile?.id === message.senderUserId
}

function isQuestionMessage(message: LiveChatMessage) {
  return /[?？]/.test(message.content || '')
}

function buildAvatarText(name: string) {
  const trimmed = (name || '').trim()
  if (!trimmed) {
    return '聊'
  }
  return trimmed.slice(0, 1).toUpperCase()
}

function scrollChatToBottom() {
  chatScrollIntoView.value = ''
  setTimeout(() => {
    chatScrollIntoView.value = 'chat-bottom-anchor'
  }, 0)
}

function normalizeMediaUrl(value: string | null | undefined) {
  const trimmed = value?.trim()
  if (!trimmed || trimmed.startsWith('mock://')) {
    return ''
  }
  return trimmed
}

function isInlineMediaUrl(value: string) {
  if (!value) {
    return false
  }
  return /^https?:\/\//i.test(value) || /^\/\//.test(value)
}

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '待定'
}

function goSquare() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/live/square' }),
  })
}
</script>

<style scoped lang="scss">
.live-page {
  min-height: 100vh;
}

.player-card,
.replay-card,
.chat-card,
.studio-shell {
  border: 1rpx solid rgba(17, 24, 39, 0.08);
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 18rpx 54rpx rgba(15, 23, 42, 0.06);
}

.live-topline,
.live-topline__actions,
.live-anchor,
.player-helper-row,
.section-head,
.studio-overlay,
.studio-tabs,
.studio-status,
.studio-compose__right,
.studio-message-meta {
  display: flex;
}

.live-topline {
  align-items: center;
  justify-content: space-between;
  gap: 24rpx;
  padding: 20rpx 10rpx 8rpx;
}

.live-topline__main {
  flex: 1;
  min-width: 0;
}

.live-topline__title {
  color: var(--wy-ink);
  font-size: 44rpx;
  font-weight: 900;
  line-height: 1.2;
}

.live-topline__actions {
  gap: 14rpx;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.live-anchor {
  align-items: center;
  gap: 16rpx;
  margin-top: 18rpx;
}

.live-anchor__avatar {
  width: 74rpx;
  height: 74rpx;
  border-radius: 50%;
  background: #dbeafe;
  flex-shrink: 0;
}

.live-anchor__avatar--fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #1d4ed8;
  font-size: 30rpx;
  font-weight: 900;
}

.live-anchor__meta {
  min-width: 0;
  flex: 1;
}

.live-anchor__name {
  color: #0f172a;
  font-size: 28rpx;
  font-weight: 800;
}

.live-anchor__sub,
.section-desc,
.player-helper-text,
.replay-url-value {
  font-size: 25rpx;
  line-height: 1.6;
}

.live-anchor__sub {
  color: var(--wy-muted);
}

.live-anchor__follow {
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, rgba(15, 23, 42, 0.88), rgba(30, 41, 59, 0.82));
  color: #fff;
  font-size: 24rpx;
  font-weight: 800;
}

.compact-btn {
  min-width: 156rpx;
}

.state-section {
  margin-top: 24rpx;
}

.player-card,
.replay-card,
.chat-card,
.studio-shell {
  margin-top: 24rpx;
  padding: 28rpx;
}

.section-head {
  justify-content: space-between;
  gap: 18rpx;
}

.section-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.section-desc {
  margin-top: 10rpx;
  color: var(--wy-muted);
}

.player-video {
  width: 100%;
  height: 420rpx;
  margin-top: 24rpx;
  border-radius: 28rpx;
  background: #0f172a;
}

.player-helper-row {
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 18rpx;
}

.player-helper-text,
.replay-url-value {
  flex: 1;
  min-width: 0;
  color: var(--wy-muted);
  word-break: break-all;
}

.replay-url-box {
  margin-top: 24rpx;
  padding: 22rpx;
  border-radius: 24rpx;
  background: #f8fafc;
}

.replay-url-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.replay-url-value {
  margin-top: 12rpx;
}

.chat-notice {
  margin-top: 24rpx;
  padding: 22rpx 24rpx;
  border-radius: 24rpx;
  background: linear-gradient(135deg, rgba(255, 237, 213, 0.9), rgba(255, 251, 235, 0.96));
}

.chat-notice--studio {
  margin-top: 0;
}

.chat-notice__label {
  color: #9a3412;
  font-size: 24rpx;
  font-weight: 800;
}

.chat-notice__content,
.chat-compose__hint,
.chat-state,
.chat-item__content,
.chat-item__time,
.studio-overlay__text,
.studio-status__main,
.studio-status__error,
.studio-message-time,
.studio-bubble,
.studio-tab,
.studio-compose__input,
.studio-compose__hint,
.studio-open-btn {
  font-size: 24rpx;
  line-height: 1.6;
}

.chat-notice__content {
  margin-top: 10rpx;
  color: #7c2d12;
}

.chat-history {
  margin-top: 24rpx;
  padding: 24rpx;
  border-radius: 24rpx;
  background: #f8fafc;
}

.chat-more-btn {
  width: 100%;
}

.chat-state {
  padding: 24rpx 0;
  color: var(--wy-muted);
  text-align: center;
}

.chat-state--error {
  color: #dc2626;
}

.chat-list {
  display: grid;
  gap: 18rpx;
  margin-top: 18rpx;
}

.chat-item {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: #fff;
}

.chat-item--teacher {
  border: 1rpx solid rgba(59, 130, 246, 0.2);
  background: linear-gradient(180deg, rgba(239, 246, 255, 0.88), #fff);
}

.chat-item__meta,
.chat-compose__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.chat-item__meta {
  margin-bottom: 8rpx;
}

.chat-item__meta-main {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
}

.chat-item__name {
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 800;
}

.chat-item__time {
  color: var(--wy-muted);
}

.chat-item__content {
  color: #334155;
  word-break: break-word;
}

.chat-compose {
  margin-top: 24rpx;
}

.chat-compose__input {
  width: 100%;
  min-height: 148rpx;
  padding: 22rpx 24rpx;
  border-radius: 24rpx;
  background: #f8fafc;
  color: var(--wy-ink);
  box-sizing: border-box;
}

.chat-compose__foot {
  margin-top: 16rpx;
}

.chat-compose__hint {
  color: var(--wy-muted);
}

.studio-shell {
  overflow: hidden;
  padding: 0;
  background:
    radial-gradient(circle at top left, rgba(255, 96, 74, 0.12), transparent 28%),
    linear-gradient(180deg, #ffffff 0%, #f7fafc 100%);
}

.studio-player {
  position: relative;
  padding: 20rpx 20rpx 0;
}

.player-video--studio {
  margin-top: 0;
  height: 396rpx;
  border-radius: 30rpx;
}

.studio-overlay {
  position: absolute;
  left: 40rpx;
  top: 40rpx;
  align-items: center;
  gap: 10rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.72);
  color: #fff;
}

.studio-live-dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: #ff5d47;
  box-shadow: 0 0 0 8rpx rgba(255, 93, 71, 0.18);
}

.studio-open-btn {
  position: absolute;
  right: 40rpx;
  bottom: 22rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
}

.studio-chat {
  padding: 24rpx 24rpx 28rpx;
}

.studio-tabs {
  gap: 18rpx;
  justify-content: center;
  padding-bottom: 18rpx;
}

.studio-tab {
  position: relative;
  margin: 0;
  padding: 6rpx 0 14rpx;
  border-radius: 0;
  border: none;
  outline: none;
  color: #94a3b8;
  font-weight: 700;
  background: transparent;
  box-shadow: none;
}

.studio-tab::after {
  border: none;
}

.studio-tab--active {
  color: #2563eb;
}

.studio-tab--active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 6rpx;
  border-radius: 999rpx;
  background: linear-gradient(90deg, #5b8cff, #6ee7f9);
}

.studio-status {
  margin-top: 18rpx;
  justify-content: space-between;
  gap: 18rpx;
}

.studio-status__main {
  color: #64748b;
  flex: 1;
}

.studio-status__error {
  color: #dc2626;
  flex-shrink: 0;
}

.studio-message-scroll {
  height: 560rpx;
  margin-top: 18rpx;
  border-radius: 30rpx;
  background: linear-gradient(180deg, #f8fafc 0%, #f1f5f9 100%);
}

.studio-message-scroll__inner {
  padding: 18rpx 18rpx 22rpx;
}

.studio-message-list {
  display: grid;
  gap: 18rpx;
  margin-top: 18rpx;
}

.studio-message-row {
  display: flex;
  gap: 16rpx;
  align-items: flex-start;
}

.studio-message-row--self {
  flex-direction: row-reverse;
}

.studio-avatar {
  display: flex;
  width: 64rpx;
  height: 64rpx;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #dbeafe, #bfdbfe);
  color: #1d4ed8;
  font-size: 28rpx;
  font-weight: 900;
  flex-shrink: 0;
}

.studio-avatar--teacher {
  background: linear-gradient(135deg, #1d4ed8, #60a5fa);
  color: #fff;
}

.studio-bubble-wrap {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.studio-message-meta {
  align-items: center;
  gap: 10rpx;
  margin-bottom: 8rpx;
}

.studio-message-row--self .studio-message-meta {
  justify-content: flex-end;
}

.studio-message-row--self .studio-bubble-wrap {
  align-items: flex-end;
}

.studio-message-name {
  color: #0f172a;
  font-size: 25rpx;
  font-weight: 800;
}

.studio-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 4rpx 10rpx;
  border-radius: 999rpx;
  font-size: 20rpx;
  font-weight: 800;
}

.studio-badge--teacher {
  background: rgba(37, 99, 235, 0.12);
  color: #2563eb;
}

.studio-badge--self {
  background: rgba(255, 109, 75, 0.12);
  color: #f97316;
}

.studio-badge--qa {
  background: rgba(16, 185, 129, 0.12);
  color: #10b981;
}

.studio-message-time {
  color: #94a3b8;
}

.studio-bubble {
  display: inline-flex;
  align-self: flex-start;
  max-width: 76%;
  padding: 16rpx 20rpx;
  border-radius: 0 26rpx 26rpx 26rpx;
  background: #fff;
  color: #334155;
  word-break: break-word;
  white-space: pre-wrap;
  box-shadow: 0 8rpx 18rpx rgba(15, 23, 42, 0.04);
}

.studio-message-row--self .studio-bubble {
  align-self: flex-end;
  border-radius: 26rpx 0 26rpx 26rpx;
  background: linear-gradient(135deg, #fff1eb, #ffe3d6);
}

.studio-bubble--teacher {
  background: linear-gradient(135deg, #eff6ff, #dbeafe);
  color: #1e3a8a;
}

.studio-compose {
  display: flex;
  gap: 16rpx;
  align-items: center;
  margin-top: 18rpx;
  padding: 18rpx 20rpx;
  border-radius: 999rpx;
  background: #fff;
  box-shadow: inset 0 0 0 1rpx rgba(148, 163, 184, 0.14);
}

.studio-compose--disabled {
  opacity: 0.72;
}

.studio-compose__input {
  flex: 1;
  min-width: 0;
  color: #334155;
}

.studio-compose__right {
  align-items: center;
  gap: 14rpx;
  flex-shrink: 0;
}

.studio-compose__hint {
  color: #94a3b8;
}

.studio-compose__send {
  display: inline-flex;
  min-width: 120rpx;
  align-items: center;
  justify-content: center;
  padding: 14rpx 24rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #5b8cff, #4774ff);
  color: #fff;
  font-weight: 800;
}

.studio-compose__send--disabled {
  background: #e2e8f0;
  color: #94a3b8;
}

.chat-bottom-anchor {
  height: 2rpx;
}
</style>
