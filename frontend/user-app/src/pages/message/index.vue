<template>
  <view class="message-page">
    <view class="page-shell">
      <PageHero title="消息中心" :subtitle="subtitle" />

      <view v-if="teacherDiscoveryLoading || recommendedTeachers.length" class="teacher-discovery-card">
        <view class="teacher-discovery-card__head">
          <view>
            <view class="teacher-discovery-card__kicker">TEACHER FLOW</view>
            <view class="teacher-discovery-card__title">讲师动态</view>
          </view>
        </view>

        <StatePanel
          v-if="teacherDiscoveryLoading"
          tone="loading"
          title="讲师动态加载中"
          description="关注讲师的课程、直播和推荐内容正在同步。"
        />

        <view v-else>
          <view v-if="recommendedTeachers.length" class="teacher-recommend-grid">
            <view
              v-for="teacher in recommendedTeachers"
              :key="teacher.teacherId"
              class="teacher-recommend-item"
              @tap="openTeacherHome(teacher.teacherId)"
            >
              <image
                v-if="teacher.avatarUrl"
                class="teacher-recommend-item__avatar"
                :src="resolveAvatarImage(teacher.avatarUrl)"
                mode="aspectFill"
              />
              <view v-else class="teacher-recommend-item__avatar teacher-recommend-item__avatar--placeholder">
                {{ teacher.displayName.slice(0, 1) }}
              </view>
              <view class="teacher-recommend-item__name">{{ teacher.displayName }}</view>
              <view class="teacher-recommend-item__meta">{{ teacher.courseCount }} 门课 · {{ teacher.followerCount }} 人关注</view>
            </view>
          </view>
        </view>
      </view>

      <StatePanel v-if="loading" tone="loading" title="消息加载中" description="正在同步系统通知、课程互动和反馈进展。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="消息加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadMessages">重新加载</button>
          <button class="secondary-btn" @tap="goCourse">去看课程</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="!items.length" tone="empty" title="暂无消息" description="收藏、评论、关注和反馈提交后，会在这里看到处理记录。">
        <template #actions>
          <button class="primary-btn" @tap="goCourse">去看课程</button>
          <button class="secondary-btn" @tap="goFeedback">提交反馈</button>
        </template>
      </StatePanel>

      <view v-else class="message-list fade-up">
        <view class="message-tools">
          <view class="unread-pill">未读 {{ unreadCount }}</view>
          <button class="secondary-btn compact-btn" :disabled="!unreadCount || marking" @tap="readAll">
            {{ marking ? '处理中' : '全部已读' }}
          </button>
        </view>

        <view v-for="item in items" :key="item.id" class="message-card" :class="{ unread: !item.read }" @tap="openDetail(item)">
          <view class="message-dot" />
          <view class="message-main">
            <view class="message-title-row">
              <text class="message-title">{{ item.title }}</text>
              <text class="message-type">{{ bizTypeLabel(item.bizType) }}</text>
            </view>
            <view class="message-content">{{ item.content }}</view>
            <view class="message-time">{{ formatTime(item.createdAt) }}</view>
          </view>
        </view>
      </view>
    </view>

    <BottomNavBar active="message" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getMessageList, markAllMessagesRead, markMessagesRead } from '@/api/interaction'
import { getTeacherDiscovery } from '@/api/teacher'
import BottomNavBar from '@/components/navigation/BottomNavBar.vue'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import { MESSAGE_DETAIL_CACHE_KEY } from '@/constants/storage'
import type { MessageItem, TeacherCardSummary, TeacherDiscoveryResponse } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'

const loading = ref(true)
const errorMsg = ref('')
const marking = ref(false)
const items = ref<MessageItem[]>([])
const unreadCount = ref(0)
const teacherDiscoveryLoading = ref(false)
const teacherDiscovery = ref<TeacherDiscoveryResponse | null>(null)
const subtitle = computed(() => `当前未读 ${unreadCount.value} 条。`)
const recommendedTeachers = computed<TeacherCardSummary[]>(
  () => (teacherDiscovery.value?.recommendedTeachers || []).filter((teacher) => teacher.following)
)

onShow(() => {
  loadMessages()
  loadTeacherDiscovery()
})

onPullDownRefresh(async () => {
  await Promise.allSettled([loadMessages(), loadTeacherDiscovery()])
  uni.stopPullDownRefresh()
})

async function loadMessages() {
  loading.value = true
  errorMsg.value = ''
  try {
    const data = await getMessageList({ page: 1, pageSize: 50 })
    items.value = data.list
    unreadCount.value = data.unreadCount
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '消息加载失败'
  } finally {
    loading.value = false
  }
}

async function loadTeacherDiscovery() {
  teacherDiscoveryLoading.value = true
  try {
    teacherDiscovery.value = await getTeacherDiscovery()
  } catch {
    teacherDiscovery.value = null
  } finally {
    teacherDiscoveryLoading.value = false
  }
}

async function readOne(item: MessageItem) {
  if (item.read || marking.value) {
    return
  }
  item.read = true
  unreadCount.value = Math.max(unreadCount.value - 1, 0)
  try {
    await markMessagesRead([item.id])
  } catch (error) {
    item.read = false
    unreadCount.value += 1
    uni.showToast({ title: error instanceof ApiError ? error.message : '标记已读失败', icon: 'none' })
  }
}

async function openDetail(item: MessageItem) {
  if (!item.read && !marking.value) {
    await readOne(item)
  }
  uni.setStorageSync(MESSAGE_DETAIL_CACHE_KEY, item)
  uni.navigateTo({ url: `/pages/message/detail?id=${item.id}` })
}

async function readAll() {
  if (!unreadCount.value || marking.value) {
    return
  }
  marking.value = true
  const snapshot = items.value.map((item) => ({ id: item.id, read: item.read }))
  items.value = items.value.map((item) => ({ ...item, read: true }))
  unreadCount.value = 0
  try {
    await markAllMessagesRead()
  } catch (error) {
    items.value = items.value.map((item) => ({ ...item, read: snapshot.find((row) => row.id === item.id)?.read ?? item.read }))
    unreadCount.value = items.value.filter((item) => !item.read).length
    uni.showToast({ title: error instanceof ApiError ? error.message : '全部已读失败', icon: 'none' })
  } finally {
    marking.value = false
  }
}

function goCourse() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function goFeedback() {
  uni.navigateTo({ url: '/pages/feedback/index' })
}

function openTeacherHome(teacherId: number) {
  uni.navigateTo({ url: `/pages/teacher/detail?id=${teacherId}` })
}

function resolveAvatarImage(src: string) {
  return resolveImageUrl(src, 'avatar')
}

function bizTypeLabel(value: string) {
  switch (value) {
    case 'live':
      return '直播'
    case 'course':
      return '课程'
    case 'order':
      return '订单'
    case 'feedback':
      return '反馈'
    case 'teacher':
      return '讲师'
    default:
      return '系统'
  }
}

function formatTime(value: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '刚刚'
}
</script>

<style scoped lang="scss">
.message-page {
  min-height: 100vh;
  padding-bottom: calc(132rpx + env(safe-area-inset-bottom));
}

.teacher-discovery-card {
  margin-top: 22rpx;
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 32rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 204, 150, 0.16), transparent 18%),
    rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow-soft);
}

.teacher-discovery-card__kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.teacher-discovery-card__title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.teacher-recommend-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 20rpx;
}

.teacher-recommend-item {
  padding: 18rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.teacher-recommend-item__avatar {
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  background: #fff0e7;
}

.teacher-recommend-item__avatar--placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 26rpx;
  font-weight: 900;
}

.teacher-recommend-item__name {
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 800;
}

.teacher-recommend-item__meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 21rpx;
  line-height: 1.5;
}

.message-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  margin-bottom: 18rpx;
}

.unread-pill {
  padding: 12rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(10, 132, 255, 0.12);
  color: var(--wy-accent-strong);
  font-size: 24rpx;
  font-weight: 800;
}

.compact-btn {
  width: 178rpx;
  min-height: 70rpx;
  font-size: 24rpx;
  line-height: 70rpx;
}

.message-list {
  margin-top: 24rpx;
}

.message-card {
  display: flex;
  gap: 18rpx;
  padding: 24rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 12rpx 34rpx rgba(15, 23, 42, 0.04);
}

.message-card + .message-card {
  margin-top: 16rpx;
}

.message-card.unread {
  border-color: rgba(10, 132, 255, 0.22);
  background: #ffffff;
}

.message-dot {
  width: 18rpx;
  height: 18rpx;
  margin-top: 12rpx;
  border-radius: 50%;
  background: #d1d5db;
}

.message-card.unread .message-dot {
  background: var(--wy-accent);
  box-shadow: 0 0 0 8rpx rgba(10, 132, 255, 0.1);
}

.message-main {
  flex: 1;
  min-width: 0;
}

.message-title-row {
  display: flex;
  justify-content: space-between;
  gap: 18rpx;
  align-items: center;
}

.message-title {
  min-width: 0;
  color: var(--wy-ink);
  font-size: 31rpx;
  font-weight: 800;
}

.message-type {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: #eef2f7;
  color: var(--wy-muted);
  font-size: 21rpx;
  white-space: nowrap;
}

.message-content {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 25rpx;
  line-height: 1.55;
}

.message-time {
  margin-top: 14rpx;
  color: var(--wy-faint);
  font-size: 22rpx;
}
</style>
