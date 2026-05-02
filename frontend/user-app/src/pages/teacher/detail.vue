<template>
  <view class="teacher-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="讲师主页加载中" description="正在同步讲师资料、课程合集和直播日历。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="讲师主页加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadShowcase">重新加载</button>
          <button class="secondary-btn" @tap="goBack">返回</button>
        </template>
      </StatePanel>

      <view v-else-if="showcase" class="fade-up">
        <view class="teacher-hero">
          <view class="teacher-hero__top">
            <image
              v-if="showcase.teacher.avatarUrl"
              class="teacher-hero__avatar"
              :src="resolveTeacherImage(showcase.teacher.avatarUrl)"
              mode="aspectFill"
            />
            <view v-else class="teacher-hero__avatar teacher-hero__avatar--placeholder">{{ teacherInitial }}</view>

            <view class="teacher-hero__main">
              <view class="teacher-hero__name">{{ showcase.teacher.displayName }}</view>
              <view class="teacher-hero__headline">{{ showcase.teacher.headline }}</view>
            </view>

            <button class="teacher-follow-btn" :disabled="followSubmitting" @tap="handleToggleFollow">
              {{ followSubmitting ? '处理中' : showcase.teacher.following ? '已关注' : '关注讲师' }}
            </button>
          </view>

          <view v-if="showcase.teacher.intro" class="teacher-hero__intro">{{ showcase.teacher.intro }}</view>
          <view v-if="showcase.teacher.tags.length" class="teacher-hero__tags">
            <text v-for="tag in showcase.teacher.tags" :key="tag" class="teacher-hero__tag">{{ tag }}</text>
          </view>

          <view class="teacher-hero__stats">
            <view class="teacher-hero__stat">
              <text class="teacher-hero__stat-value">{{ showcase.teacher.courseCount }}</text>
              <text class="teacher-hero__stat-label">公开课程</text>
            </view>
            <view class="teacher-hero__stat">
              <text class="teacher-hero__stat-value">{{ showcase.teacher.studentCount }}</text>
              <text class="teacher-hero__stat-label">学习学员</text>
            </view>
            <view class="teacher-hero__stat">
              <text class="teacher-hero__stat-value">{{ showcase.teacher.followerCount }}</text>
              <text class="teacher-hero__stat-label">关注人数</text>
            </view>
            <view class="teacher-hero__stat">
              <text class="teacher-hero__stat-value">{{ showcase.teacher.livingLiveCount + showcase.teacher.upcomingLiveCount }}</text>
              <text class="teacher-hero__stat-label">直播安排</text>
            </view>
          </view>
        </view>

        <view class="section-card">
          <view class="section-head">
            <view>
              <view class="section-kicker">LIVE CALENDAR</view>
              <view class="section-title">讲师直播日历</view>
            </view>
          </view>

          <view v-if="showcase.liveCalendar.length" class="live-list">
            <view v-for="item in showcase.liveCalendar" :key="item.roomId" class="live-item" @tap="openLiveRoom(item.roomId)">
              <view class="live-item__main">
                <view class="live-item__top">
                  <text class="live-item__title">{{ item.title }}</text>
                  <text class="live-item__status" :class="`live-item__status--${liveStatusClass(item.liveStatus)}`">{{ liveStatusLabel(item.liveStatus) }}</text>
                </view>
                <view class="live-item__meta">{{ formatLiveTime(item.startTime, item.endTime) }}</view>
                <view class="live-item__desc">{{ item.summary || accessTypeLabel(item.accessType) }}</view>
              </view>
              <text class="live-item__arrow">›</text>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="这位讲师暂时没有公开直播安排"
            description="你可以先关注讲师，后续一有新场次就更容易回到这里。"
          />
        </view>

        <view class="section-card">
          <view class="section-head">
            <view>
              <view class="section-kicker">COURSE COLLECTION</view>
              <view class="section-title">讲师课程合集</view>
            </view>
          </view>

          <view v-if="showcase.courses.length" class="course-list">
            <view v-for="item in showcase.courses" :key="item.id" class="course-item" @tap="openCourse(item.id)">
              <image class="course-item__cover" :src="resolveTeacherImage(item.coverUrl)" mode="aspectFill" />
              <view class="course-item__main">
                <view class="course-item__badges">
                  <text class="course-item__badge">{{ item.contentForm }}</text>
                  <text class="course-item__badge course-item__badge--soft">{{ item.lessonCount }} 节</text>
                </view>
                <view class="course-item__title">{{ item.title }}</view>
                <view class="course-item__meta">{{ item.buyCount }} 人学习 · {{ item.avgRating > 0 ? `${item.avgRating.toFixed(1)} 分` : '持续更新' }}</view>
              </view>
              <text class="course-item__price">{{ formatPrice(item.priceCent, item.payType, item.owned) }}</text>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="这位讲师还没有公开课程"
            description="可以先关注讲师，后续新课上架时再回来查看。"
          />
        </view>

        <view class="section-card">
          <view class="section-head">
            <view>
              <view class="section-kicker">RECENT UPDATES</view>
              <view class="section-title">最近动态</view>
            </view>
          </view>

          <view v-if="showcase.dynamics.length" class="dynamic-list">
            <view v-for="item in showcase.dynamics" :key="item.id" class="dynamic-item" @tap="openDynamic(item)">
              <view class="dynamic-item__chip">{{ item.chip }}</view>
              <view class="dynamic-item__title">{{ item.title }}</view>
              <view class="dynamic-item__summary">{{ item.summary }}</view>
              <view class="dynamic-item__time">{{ formatDateTimeLabel(item.happenedAt) }}</view>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="还没有新的讲师动态"
            description="先关注讲师，后续课程和直播更新会更容易回到这里。"
          />
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getTeacherShowcase } from '@/api/teacher'
import { toggleFollow } from '@/api/interaction'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { TeacherDynamicItem, TeacherShowcaseResponse } from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { formatCoursePrice } from '@/utils/trade'

const teacherId = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const followSubmitting = ref(false)
const showcase = ref<TeacherShowcaseResponse | null>(null)

const teacherInitial = computed(() => showcase.value?.teacher.displayName?.slice(0, 1) || '讲')

onLoad((query) => {
  teacherId.value = Number(query?.id || 0)
  loadShowcase()
})

async function loadShowcase() {
  if (!teacherId.value) {
    errorMsg.value = '缺少讲师编号，无法打开讲师主页。'
    loading.value = false
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    showcase.value = await getTeacherShowcase(teacherId.value)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '讲师主页加载失败'
  } finally {
    loading.value = false
  }
}

async function handleToggleFollow() {
  if (!showcase.value?.teacher.teacherId || followSubmitting.value) {
    return
  }
  followSubmitting.value = true
  try {
    const response = await toggleFollow(showcase.value.teacher.teacherId)
    showcase.value = {
      ...showcase.value,
      teacher: {
        ...showcase.value.teacher,
        following: response.active,
        followerCount: Math.max(0, showcase.value.teacher.followerCount + (response.active ? 1 : -1)),
      },
    }
    uni.showToast({ title: response.active ? '已关注讲师' : '已取消关注', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '操作失败', icon: 'none' })
  } finally {
    followSubmitting.value = false
  }
}

function openCourse(courseId: number) {
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId}` })
}

function openLiveRoom(roomId: number) {
  uni.navigateTo({ url: `/pages/live/room?id=${roomId}` })
}

function openDynamic(item: TeacherDynamicItem) {
  if (item.dynamicType === 'LIVE' && item.roomId) {
    openLiveRoom(item.roomId)
    return
  }
  if (item.courseId) {
    openCourse(item.courseId)
  }
}

function goBack() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/course/home' }),
  })
}

function liveStatusLabel(value: number) {
  switch (value) {
    case 1:
      return '直播中'
    case 0:
      return '未开始'
    default:
      return '已结束'
  }
}

function liveStatusClass(value: number) {
  switch (value) {
    case 1:
      return 'live'
    case 0:
      return 'upcoming'
    default:
      return 'ended'
  }
}

function accessTypeLabel(value: 'PUBLIC' | 'TEACHER_MEMBER') {
  return value === 'TEACHER_MEMBER' ? '仅讲师会员可见' : '公开直播'
}

function formatLiveTime(startTime: string, endTime: string | null) {
  const start = formatDateTimeLabel(startTime)
  const end = endTime ? endTime.replace('T', ' ').slice(11, 16) : ''
  return end ? `${start} - ${end}` : start
}

function formatDateTimeLabel(value: string) {
  return value ? value.replace('T', ' ').slice(5, 16) : '刚刚'
}

function formatPrice(priceCent: number, payType: 'FREE' | 'PAID', owned = false) {
  return formatCoursePrice(priceCent, payType, owned)
}

function resolveTeacherImage(src: string | null) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.teacher-detail-page {
  min-height: 100vh;
}

.teacher-hero,
.section-card {
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow-soft);
}

.section-card {
  margin-top: 24rpx;
}

.teacher-hero {
  overflow: hidden;
  background:
    radial-gradient(circle at 82% 18%, rgba(255, 202, 138, 0.24), transparent 18%),
    linear-gradient(135deg, rgba(255, 144, 100, 0.18), rgba(255, 255, 255, 0.98));
}

.teacher-hero__top,
.teacher-hero__stats,
.live-item,
.course-item,
.section-head,
.live-item__top {
  display: flex;
}

.teacher-hero__top {
  align-items: center;
  gap: 18rpx;
}

.teacher-hero__avatar {
  width: 112rpx;
  height: 112rpx;
  border-radius: 50%;
  background: #fff0e7;
  flex-shrink: 0;
}

.teacher-hero__avatar--placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 40rpx;
  font-weight: 900;
}

.teacher-hero__main {
  min-width: 0;
  flex: 1;
}

.teacher-hero__name {
  color: var(--wy-ink);
  font-size: 40rpx;
  font-weight: 900;
}

.teacher-hero__headline,
.teacher-hero__intro {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.65;
}

.teacher-follow-btn {
  min-width: 168rpx;
  min-height: 72rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.12);
  color: var(--wy-accent);
  font-size: 23rpx;
  font-weight: 800;
  line-height: 72rpx;
}

.teacher-hero__tags,
.course-item__badges {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 18rpx;
}

.teacher-hero__tag,
.course-item__badge,
.dynamic-item__chip {
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 20rpx;
  font-weight: 800;
}

.teacher-hero__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14rpx;
  margin-top: 22rpx;
}

.teacher-hero__stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.72);
}

.teacher-hero__stat-value {
  display: block;
  color: var(--wy-accent);
  font-size: 32rpx;
  font-weight: 900;
}

.teacher-hero__stat-label {
  display: block;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 20rpx;
}

.section-head {
  justify-content: space-between;
  align-items: end;
  gap: 18rpx;
}

.section-kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.section-title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.live-list,
.dynamic-list {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  margin-top: 22rpx;
}

.live-item,
.dynamic-item {
  padding: 20rpx 22rpx;
  border-radius: 26rpx;
  background: #fffaf7;
}

.live-item {
  align-items: center;
  gap: 16rpx;
}

.live-item__main {
  min-width: 0;
  flex: 1;
}

.live-item__top {
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.live-item__title,
.course-item__title,
.dynamic-item__title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 900;
  line-height: 1.38;
}

.live-item__status {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  font-size: 20rpx;
  font-weight: 800;
  white-space: nowrap;
}

.live-item__status--live {
  background: rgba(251, 84, 79, 0.14);
  color: var(--wy-accent);
}

.live-item__status--upcoming {
  background: rgba(10, 132, 255, 0.12);
  color: var(--wy-accent-strong);
}

.live-item__status--ended {
  background: #eef2f7;
  color: var(--wy-muted);
}

.live-item__meta,
.live-item__desc,
.course-item__meta,
.dynamic-item__summary,
.dynamic-item__time {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.6;
}

.live-item__arrow {
  color: var(--wy-faint);
  font-size: 34rpx;
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  margin-top: 22rpx;
}

.course-item {
  align-items: center;
  gap: 18rpx;
  padding: 18rpx;
  border-radius: 28rpx;
  background: #fffaf7;
}

.course-item__cover {
  width: 168rpx;
  height: 124rpx;
  border-radius: 20rpx;
  background: #fff0e7;
  flex-shrink: 0;
}

.course-item__main {
  min-width: 0;
  flex: 1;
}

.course-item__badge--soft {
  background: #fff2ea;
  color: #9f8475;
}

.course-item__price {
  color: #d9480f;
  font-size: 26rpx;
  font-weight: 800;
  white-space: nowrap;
}

.dynamic-item__time {
  margin-top: 12rpx;
}
</style>
