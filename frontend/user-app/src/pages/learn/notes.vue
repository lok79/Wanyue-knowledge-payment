<template>
  <view class="course-notes-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在整理课程笔记" description="跨课时笔记正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="课程笔记加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadNotes">重新加载</button>
          <button class="secondary-btn" @tap="goBack">返回</button>
        </template>
      </StatePanel>

      <view v-else class="fade-up">
        <PageHero title="课程笔记" :subtitle="heroSubtitle" />

        <view v-if="notes.length" class="course-drawer">
          <view class="course-drawer__head" @tap="toggleCourseDrawer">
            <view class="course-drawer__main">
              <view class="course-drawer__title">{{ displayCourseTitle }}</view>
              <view class="course-drawer__meta">{{ notes.length }} 条笔记 · {{ lessonGroups.length }} 个课时</view>
            </view>
            <view class="course-drawer__chevron" :class="{ 'course-drawer__chevron--open': courseDrawerOpen }">›</view>
          </view>

          <view class="drawer-panel" :class="{ 'drawer-panel--open': courseDrawerOpen }">
            <view class="drawer-panel__inner">
              <view v-for="group in lessonGroups" :key="group.lessonId" class="lesson-drawer">
                <view class="lesson-drawer__head" @tap="toggleLessonDrawer(group.lessonId)">
                  <view class="lesson-drawer__main">
                    <view class="lesson-drawer__title">{{ group.lessonTitle }}</view>
                    <view class="lesson-drawer__meta">{{ group.notes.length }} 条笔记 · 最近更新 {{ formatDateTimeLabel(group.latestUpdatedAt) }}</view>
                  </view>
                  <view class="lesson-drawer__right">
                    <text class="lesson-drawer__count">{{ group.notes.length }}</text>
                    <text class="lesson-drawer__chevron" :class="{ 'lesson-drawer__chevron--open': isLessonDrawerOpen(group.lessonId) }">›</text>
                  </view>
                </view>

                <view class="drawer-panel drawer-panel--nested" :class="{ 'drawer-panel--open': isLessonDrawerOpen(group.lessonId) }">
                  <view class="drawer-panel__inner">
                    <view v-for="note in group.notes" :key="note.id" class="note-entry">
                      <view class="note-entry__head">
                        <text class="note-entry__time">{{ formatNoteTimestamp(note.timestampSec) }}</text>
                        <text class="note-entry__date">{{ formatDateTimeLabel(note.updatedAt || note.createdAt) }}</text>
                      </view>
                      <view class="note-entry__content">{{ note.content }}</view>
                      <view class="note-entry__foot">
                        <text>{{ note.isPublic ? '公开笔记' : '私密笔记' }}</text>
                        <button class="ghost-btn compact-btn note-entry__btn" @tap="goStudyNote(note)">前往课时</button>
                      </view>
                    </view>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </view>

        <StatePanel
          v-else
          tone="empty"
          title="这门课还没有笔记"
          description="回到学习页记录第一条笔记，后续复习会更高效。"
        >
          <template #actions>
            <button class="primary-btn" @tap="goBack">返回学习页</button>
          </template>
        </StatePanel>

        <button
          v-if="notes.length && hasMore"
          class="secondary-btn notes-load-more"
          :disabled="loadingMore"
          @tap="loadMore"
        >
          {{ loadingMore ? '加载中' : '加载更多' }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getMyNotesByCourse } from '@/api/note'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { NoteItem } from '@/types/api'

type LessonNoteGroup = {
  lessonId: number
  lessonTitle: string
  notes: NoteItem[]
  latestUpdatedAt: string | null
}

const courseId = ref(0)
const courseTitle = ref('')
const loading = ref(true)
const loadingMore = ref(false)
const errorMsg = ref('')
const notes = ref<NoteItem[]>([])
const page = ref(1)
const pageSize = 20
const total = ref(0)
const courseDrawerOpen = ref(true)
const openLessonIds = ref<number[]>([])

const hasMore = computed(() => notes.value.length < total.value)
const displayCourseTitle = computed(() => courseTitle.value || (courseId.value ? `课程 #${courseId.value}` : '当前课程'))
const heroSubtitle = computed(() => `同一课程的笔记会收在一起，并按课时抽屉展开，复习时更容易定位。`)

const lessonGroups = computed<LessonNoteGroup[]>(() => {
  const groups = new Map<number, LessonNoteGroup>()
  notes.value.forEach((note) => {
    const lessonTitle = note.lessonTitle || `课时 #${note.lessonId}`
    const current = groups.get(note.lessonId)
    if (!current) {
      groups.set(note.lessonId, {
        lessonId: note.lessonId,
        lessonTitle,
        notes: [note],
        latestUpdatedAt: note.updatedAt || note.createdAt || null,
      })
      return
    }
    current.notes.push(note)
    const currentTime = current.latestUpdatedAt ? new Date(current.latestUpdatedAt).getTime() : 0
    const nextTime = note.updatedAt || note.createdAt
    if (nextTime && new Date(nextTime).getTime() > currentTime) {
      current.latestUpdatedAt = nextTime
    }
  })

  return Array.from(groups.values()).map((group) => ({
    ...group,
    notes: [...group.notes].sort((left, right) => left.timestampSec - right.timestampSec || new Date(left.createdAt).getTime() - new Date(right.createdAt).getTime()),
  }))
})

onLoad((query) => {
  courseId.value = Number(query?.courseId || 0)
  courseTitle.value = String(query?.courseTitle || '')
  loadNotes()
})

async function loadNotes() {
  if (!courseId.value) {
    errorMsg.value = '缺少课程编号，无法查看课程笔记。'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    const response = await getMyNotesByCourse(courseId.value, 1, pageSize)
    notes.value = response.list
    page.value = response.page
    total.value = response.total
    syncLessonDrawerState()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '课程笔记加载失败'
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  if (!courseId.value || !hasMore.value || loadingMore.value) {
    return
  }
  loadingMore.value = true
  try {
    const nextPage = page.value + 1
    const response = await getMyNotesByCourse(courseId.value, nextPage, pageSize)
    notes.value = notes.value.concat(response.list)
    page.value = response.page
    total.value = response.total
    syncLessonDrawerState()
  } catch (error) {
    uni.showToast({
      title: error instanceof ApiError ? error.message : '加载失败',
      icon: 'none',
    })
  } finally {
    loadingMore.value = false
  }
}

function syncLessonDrawerState() {
  const lessonIds = lessonGroups.value.map((group) => group.lessonId)
  openLessonIds.value = openLessonIds.value.filter((lessonId) => lessonIds.includes(lessonId))
  if (!openLessonIds.value.length && lessonIds.length) {
    openLessonIds.value = [lessonIds[0]]
  }
}

function toggleCourseDrawer() {
  courseDrawerOpen.value = !courseDrawerOpen.value
}

function toggleLessonDrawer(lessonId: number) {
  if (openLessonIds.value.includes(lessonId)) {
    openLessonIds.value = openLessonIds.value.filter((item) => item !== lessonId)
    return
  }
  openLessonIds.value = openLessonIds.value.concat(lessonId)
}

function isLessonDrawerOpen(lessonId: number) {
  return openLessonIds.value.includes(lessonId)
}

function goStudyNote(note: NoteItem) {
  uni.navigateTo({
    url: `/pages/learn/study?courseId=${note.courseId}&lessonId=${note.lessonId}&noteSec=${note.timestampSec}`,
  })
}

function goBack() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/learn/index' }),
  })
}

function formatDateTimeLabel(value: string | null | undefined) {
  if (!value) {
    return '尚未记录'
  }
  return value.replace('T', ' ').slice(5, 16)
}

function formatNoteTimestamp(value: number) {
  const safeValue = Math.max(0, Math.round(value || 0))
  const minute = Math.floor(safeValue / 60)
  const second = safeValue % 60
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}
</script>

<style scoped lang="scss">
.course-notes-page {
  min-height: 100vh;
}

.course-drawer,
.lesson-drawer {
  border: 1rpx solid rgba(17, 24, 39, 0.08);
  border-radius: 30rpx;
  background:
    radial-gradient(circle at top right, rgba(10, 132, 255, 0.1), transparent 28%),
    rgba(255, 255, 255, 0.96);
  box-shadow: 0 18rpx 48rpx rgba(15, 23, 42, 0.06);
}

.course-drawer {
  overflow: hidden;
}

.course-drawer__head,
.lesson-drawer__head,
.note-entry__head,
.note-entry__foot,
.lesson-drawer__right {
  display: flex;
  align-items: center;
}

.course-drawer__head,
.lesson-drawer__head,
.note-entry__head,
.note-entry__foot {
  justify-content: space-between;
  gap: 18rpx;
}

.course-drawer__head,
.lesson-drawer__head {
  padding: 28rpx;
}

.course-drawer__main,
.lesson-drawer__main {
  min-width: 0;
  flex: 1;
}

.course-drawer__title,
.lesson-drawer__title {
  color: var(--wy-ink);
  font-weight: 900;
  line-height: 1.35;
}

.course-drawer__title {
  font-size: 36rpx;
}

.lesson-drawer__title {
  font-size: 30rpx;
}

.course-drawer__meta,
.lesson-drawer__meta,
.note-entry__date,
.note-entry__foot {
  color: var(--wy-muted);
  font-size: 23rpx;
}

.course-drawer__meta,
.lesson-drawer__meta {
  margin-top: 10rpx;
  line-height: 1.6;
}

.course-drawer__chevron,
.lesson-drawer__chevron {
  color: var(--wy-muted);
  font-size: 36rpx;
  font-weight: 700;
  transform: rotate(90deg);
  transition: transform 180ms ease, color 180ms ease;
}

.course-drawer__chevron--open,
.lesson-drawer__chevron--open {
  color: var(--wy-accent);
  transform: rotate(-90deg);
}

.lesson-drawer__right {
  gap: 12rpx;
}

.lesson-drawer__count {
  min-width: 44rpx;
  height: 44rpx;
  padding: 0 12rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
  line-height: 44rpx;
  text-align: center;
}

.drawer-panel {
  display: grid;
  grid-template-rows: 0fr;
  transition: grid-template-rows 220ms ease;
}

.drawer-panel--open {
  grid-template-rows: 1fr;
}

.drawer-panel__inner {
  min-height: 0;
  overflow: hidden;
}

.drawer-panel--nested .drawer-panel__inner {
  padding: 0 24rpx 24rpx;
}

.lesson-drawer {
  margin: 0 24rpx 24rpx;
  overflow: hidden;
  background:
    radial-gradient(circle at top right, rgba(255, 179, 71, 0.1), transparent 28%),
    rgba(248, 250, 252, 0.96);
  box-shadow: none;
}

.note-entry + .note-entry {
  margin-top: 16rpx;
}

.note-entry {
  padding: 22rpx;
  border-radius: 24rpx;
  background: #fff;
  border: 1rpx solid rgba(17, 24, 39, 0.06);
}

.note-entry__time {
  color: var(--wy-ink);
  font-size: 24rpx;
  font-weight: 800;
}

.note-entry__content {
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 27rpx;
  line-height: 1.75;
  white-space: pre-wrap;
}

.note-entry__foot {
  margin-top: 18rpx;
}

.note-entry__btn {
  min-width: 148rpx;
  min-height: 64rpx;
  padding: 0 18rpx;
  font-size: 22rpx;
  line-height: 64rpx;
}

.compact-btn,
.notes-load-more {
  min-height: 82rpx;
  font-size: 25rpx;
  line-height: 82rpx;
}

.notes-load-more {
  width: 100%;
  margin-top: 24rpx;
}
</style>
