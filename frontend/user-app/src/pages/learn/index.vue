<template>
  <view class="learn-center-page">
    <view class="page-shell">
      <PageHero title="学习中心" subtitle="" />

      <StatePanel v-if="loading" tone="loading" title="正在同步课程进度" description="已购课程和最近学习位置正在整理。" >
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="课程加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadCourses">重新加载</button>
          <button class="secondary-btn" @tap="goCourseList">去选课</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="!sortedCourses.length"
        tone="empty"
        title="你还没有可学习的课程"
        description="先完成支付购买，再回到这里继续学习。"
      >
        <template #actions>
          <button class="primary-btn" @tap="goCourseList">去选课</button>
          <button class="secondary-btn" @tap="goOrders">查看订单</button>
        </template>
      </StatePanel>

      <view v-else class="learn-content fade-up">
        <view class="learn-summary-card">
          <view class="learn-summary-card__badge">LEARNING HUB</view>
          <view class="learn-summary-card__title">今天继续把进度往前推一点</view>
          <view class="learn-summary-card__subtitle">
            <!-- 用更清晰的课程编排和进度反馈，把“想学”真正变成“学完”。 -->
          </view>
          <view class="learn-summary-stats">
            <view class="learn-summary-stat">
              <text class="learn-summary-stat__value">{{ summary.total }}</text>
              <text class="learn-summary-stat__label">已购课程</text>
            </view>
            <view class="learn-summary-stat">
              <text class="learn-summary-stat__value">{{ summary.inProgress }}</text>
              <text class="learn-summary-stat__label">学习中</text>
            </view>
            <view class="learn-summary-stat">
              <text class="learn-summary-stat__value">{{ summary.completed }}</text>
              <text class="learn-summary-stat__label">已完成</text>
            </view>
          </view>
        </view>

        <view class="plan-card">
          <view class="section-block__head">
            <view>
              <view class="section-block__kicker">LEARNING PLAN</view>
              <view class="section-block__title">学习计划</view>
            </view>
            <button class="section-link" @tap="openPlanManager">管理计划</button>
          </view>

          <StatePanel
            v-if="planLoading"
            tone="loading"
            title="正在整理学习计划"
            description="本周目标、提醒设置和稍后学队列正在同步。"
          />
          <StatePanel
            v-else-if="planErrorMsg"
            tone="error"
            title="学习计划加载失败"
            :description="planErrorMsg"
          >
            <template #actions>
              <button class="primary-btn" @tap="loadPlan">重新加载</button>
            </template>
          </StatePanel>
          <view v-else-if="plan" class="plan-card__body">
            <view class="plan-card__stats">
              <view class="plan-stat">
                <text class="plan-stat__value">{{ plan.weeklyTargetMinutes }}</text>
                <text class="plan-stat__label">本周目标(分)</text>
              </view>
              <view class="plan-stat">
                <text class="plan-stat__value">{{ plan.weekLearnedMinutes }}</text>
                <text class="plan-stat__label">本周已学(分)</text>
              </view>
              <view class="plan-stat">
                <text class="plan-stat__value">{{ plan.todaySuggestedMinutes }}</text>
                <text class="plan-stat__label">今日建议(分)</text>
              </view>
            </view>

            <view class="plan-progress">
              <view class="plan-progress__head">
                <text>本周完成度</text>
                <text>{{ plan.weeklyProgressPercent }}%</text>
              </view>
              <view class="plan-progress__track">
                <view class="plan-progress__fill" :style="{ width: `${plan.weeklyProgressPercent}%` }" />
              </view>
              <view class="plan-progress__foot">
                <text>{{ plan.reminderEnabled ? `提醒时间 ${plan.reminderTime}` : '提醒未开启' }}</text>
                <text>剩余 {{ plan.remainingMinutes }} 分 / {{ plan.remainingDays }} 天</text>
              </view>
            </view>

            <view class="plan-card__queue-head">
              <text>最近学习</text>
              <text>{{ plan.focusCourse ? '第一优先' : '暂无课程' }}</text>
            </view>
            <view v-if="plan.focusCourse" class="plan-task-list">
              <view
                :key="`focus-${plan.focusCourse.courseId}`"
                class="plan-task"
                @tap="openPlanCourse(plan.focusCourse)"
              >
                <view class="plan-task__main">
                  <view class="plan-task__title">{{ plan.focusCourse.title }}</view>
                  <view class="plan-task__meta">{{ plan.focusCourse.teacherName }} · {{ plan.focusCourse.sourceLabel }}</view>
                </view>
                <text class="plan-task__action">{{ plan.focusCourse.continueLessonId ? '继续学习' : '打开课程' }}</text>
              </view>
            </view>
            <StatePanel
              v-else
              tone="empty"
              title="还没有最近学习课程"
              description="先进入一门课程开始学习，这里会自动成为你的第一优先。"
            >
              <template #actions>
                <button class="primary-btn" @tap="goCourseList">去选课</button>
              </template>
            </StatePanel>

            <view class="plan-card__queue-head plan-card__queue-head--separate">
              <text>稍后学队列</text>
              <text>{{ plan.queueCount }} 门在稍后学队列</text>
            </view>
            <view v-if="plan.queue.length" class="plan-task-list">
              <view
                v-for="item in plan.queue"
                :key="`queue-${item.courseId}`"
                class="plan-task"
                @tap="openPlanCourse(item)"
              >
                <view class="plan-task__main">
                  <view class="plan-task__title">{{ item.title }}</view>
                  <view class="plan-task__meta">{{ item.teacherName }} · {{ item.sourceLabel }}</view>
                </view>
                <text class="plan-task__action">{{ item.continueLessonId ? '继续学习' : '打开课程' }}</text>
              </view>
            </view>
            <StatePanel
              v-else
              tone="empty"
              title="稍后学队列还是空的"
              description="到课程详情点击加入稍后学，这里会自动收纳。"
            />
          </view>
        </view>

        <view class="section-block">
          <view class="section-block__head">
            <view>
              <view class="section-block__kicker">COURSE TRACKS</view>
              <view class="section-block__title">我的课程</view>
            </view>
          </view>

          <view class="course-track-list">
            <view v-for="course in sortedCourses" :key="course.courseId" class="course-track-card">
              <image class="course-track-card__cover" :src="resolveCourseImage(course.coverUrl)" mode="aspectFill" />

              <view class="course-track-card__main">
                <view class="course-track-card__badges">
                  <text class="course-track-card__badge">{{ course.contentForm }}</text>
                  <text class="course-track-card__badge course-track-card__badge--soft">{{ course.learnedLessonCount }}/{{ course.lessonCount }} 节</text>
                </view>
                <view class="course-track-card__title">{{ course.title }}</view>
                <view class="course-track-card__meta">{{ course.teacherName }}</view>

                <view class="course-track-progress">
                  <view class="course-track-progress__head">
                    <text>总进度</text>
                    <text>{{ formatProgressPercent(course.overallProgressPercentDecimal ?? course.overallProgressPercent) }}</text>
                  </view>
                  <view class="course-track-progress__track">
                    <view class="course-track-progress__fill" :style="{ width: `${progressBarWidth(course)}%` }" />
                  </view>
                  <view class="course-track-progress__foot">
                    <text>{{ course.continueLessonTitle || '等待开始第一节课' }}</text>
                    <text>{{ formatDateTimeLabel(course.lastLearnAt) }}</text>
                  </view>
                </view>

                <view class="course-track-card__actions">
                  <button
                    v-if="course.certificateId"
                    class="secondary-btn course-track-card__btn"
                    @tap="openCertificate(course.certificateId)"
                  >
                    查看证书
                  </button>
                  <button
                    v-else
                    class="secondary-btn course-track-card__btn"
                    @tap="openCourseDetail(course.courseId)"
                  >
                    课程详情
                  </button>
                  <button
                    class="primary-btn course-track-card__btn"
                    :disabled="!course.continueLessonId"
                    @tap="continueStudy(course)"
                  >
                    {{ course.continueLessonId ? '继续学习' : '等待课时' }}
                  </button>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>

    <BottomNavBar active="learn" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { getLearningPlan, getMyCourses } from '@/api/learn'
import { ApiError } from '@/api/http'
import BottomNavBar from '@/components/navigation/BottomNavBar.vue'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { LearningPlanCourseItem, LearningPlanOverview, MyCourseItem } from '@/types/api'
import { useAuthStore } from '@/stores/auth'
import { resolveImageUrl } from '@/utils/media'

const authStore = useAuthStore()
const loading = ref(false)
const errorMsg = ref('')
const courses = ref<MyCourseItem[]>([])
const planLoading = ref(false)
const planErrorMsg = ref('')
const plan = ref<LearningPlanOverview | null>(null)

const sortedCourses = computed(() => {
  return [...courses.value].sort((left, right) => {
    const leftTime = left.lastLearnAt ? new Date(left.lastLearnAt).getTime() : 0
    const rightTime = right.lastLearnAt ? new Date(right.lastLearnAt).getTime() : 0
    if (leftTime !== rightTime) {
      return rightTime - leftTime
    }
    return (right.overallProgressPercentDecimal ?? right.overallProgressPercent) - (left.overallProgressPercentDecimal ?? left.overallProgressPercent)
  })
})

const summary = computed(() => {
  const total = sortedCourses.value.filter((item) => item.purchased !== false).length
  const completed = sortedCourses.value.filter((item) => isCourseCompleted(item)).length
  const inProgress = sortedCourses.value.filter((item) => isCourseInProgress(item)).length
  return {
    total,
    completed,
    inProgress,
  }
})

onShow(() => {
  if (!authStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  loadCourses()
  loadPlan()
})

async function loadCourses() {
  loading.value = true
  errorMsg.value = ''
  try {
    const response = await getMyCourses()
    courses.value = response.list
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '我的课程加载失败'
  } finally {
    loading.value = false
  }
}

async function loadPlan() {
  planLoading.value = true
  planErrorMsg.value = ''
  try {
    plan.value = await getLearningPlan()
  } catch (error) {
    planErrorMsg.value = error instanceof ApiError ? error.message : '学习计划加载失败'
  } finally {
    planLoading.value = false
  }
}

function continueStudy(course: MyCourseItem) {
  if (!course.continueLessonId) {
    return
  }
  uni.navigateTo({ url: `/pages/learn/study?courseId=${course.courseId}&lessonId=${course.continueLessonId}` })
}

function openCourseDetail(courseId: number) {
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId}` })
}

function openCertificate(certificateId: number) {
  uni.navigateTo({ url: `/pages/certificate/detail?id=${certificateId}` })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function goOrders() {
  uni.navigateTo({ url: '/pages/order/list' })
}

function openPlanManager() {
  uni.navigateTo({ url: '/pages/learn/plan' })
}

function openPlanCourse(item: LearningPlanCourseItem) {
  if (item.continueLessonId) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${item.courseId}&lessonId=${item.continueLessonId}` })
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${item.courseId}` })
}

function formatDateTimeLabel(value: string | null) {
  if (!value) {
    return '尚未开始'
  }
  return value.replace('T', ' ').slice(5, 16)
}

function progressBarWidth(course: MyCourseItem) {
  return Math.max(0, Math.min(100, course.overallProgressPercentDecimal ?? course.overallProgressPercent))
}

function isCourseCompleted(course: MyCourseItem) {
  return progressBarWidth(course) >= 100 || course.learnedLessonCount >= course.lessonCount
}

function isCourseInProgress(course: MyCourseItem) {
  if (isCourseCompleted(course)) {
    return false
  }
  return progressBarWidth(course) > 0 || Boolean(course.lastLearnAt)
}

function formatProgressPercent(value: number) {
  const safeValue = Math.max(0, Math.min(100, Number.isFinite(value) ? value : 0))
  const truncated = Math.floor(safeValue * 10) / 10
  return Number.isInteger(truncated) ? `${truncated}%` : `${truncated.toFixed(1)}%`
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.learn-center-page {
  min-height: 100vh;
  padding-bottom: calc(136rpx + env(safe-area-inset-bottom));
}

.learn-content {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
}

.learn-summary-card {
  position: relative;
  overflow: hidden;
  padding: 30rpx;
  border-radius: 38rpx;
  background:
    radial-gradient(circle at 84% 18%, rgba(255, 198, 130, 0.26), transparent 16%),
    linear-gradient(135deg, #ff8d68 0%, var(--wy-accent) 54%, #f24f4d 100%);
  box-shadow: 0 28rpx 72rpx rgba(251, 84, 79, 0.22);
}

.learn-summary-card__badge {
  display: inline-flex;
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  color: #fff7f1;
  font-size: 20rpx;
  font-weight: 800;
  letter-spacing: 1rpx;
}

.learn-summary-card__title {
  margin-top: 18rpx;
  color: #ffffff;
  font-size: 46rpx;
  font-weight: 900;
  line-height: 1.12;
}

.learn-summary-card__subtitle {
  max-width: 520rpx;
  margin-top: 14rpx;
  color: rgba(255, 248, 242, 0.9);
  font-size: 24rpx;
  line-height: 1.65;
}

.learn-summary-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
  margin-top: 26rpx;
}

.learn-summary-stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.14);
}

.learn-summary-stat__value {
  display: block;
  color: #ffffff;
  font-size: 34rpx;
  font-weight: 900;
}

.learn-summary-stat__label {
  display: block;
  margin-top: 8rpx;
  color: rgba(255, 248, 242, 0.88);
  font-size: 20rpx;
}

.resume-card,
.section-block,
.plan-card {
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--wy-shadow-soft);
}

.resume-card__head,
.section-block__head {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 18rpx;
}

.resume-card__kicker,
.section-block__kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.resume-card__title,
.section-block__title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.section-link {
  min-width: 140rpx;
  min-height: 60rpx;
  padding: 0 18rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 22rpx;
  line-height: 60rpx;
}

.plan-card__body {
  margin-top: 22rpx;
}

.plan-card__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
}

.plan-stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.plan-stat__value {
  display: block;
  color: var(--wy-accent);
  font-size: 34rpx;
  font-weight: 900;
}

.plan-stat__label {
  display: block;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 20rpx;
}

.plan-progress {
  margin-top: 20rpx;
  padding: 20rpx 22rpx;
  border-radius: 26rpx;
  background: #fffdfa;
  border: 1rpx solid rgba(251, 84, 79, 0.1);
}

.plan-progress__head,
.plan-progress__foot,
.plan-card__queue-head,
.plan-task {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.plan-progress__head,
.plan-card__queue-head {
  color: var(--wy-ink);
  font-size: 24rpx;
  font-weight: 800;
}

.plan-progress__track {
  overflow: hidden;
  height: 14rpx;
  margin-top: 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
}

.plan-progress__fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #ff8e5c, var(--wy-accent));
}

.plan-progress__foot {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 21rpx;
}

.plan-card__queue-head {
  margin-top: 22rpx;
}

.plan-card__queue-head--separate {
  margin-top: 26rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid rgba(119, 69, 41, 0.08);
}

.plan-task-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 14rpx;
}

.plan-task {
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: rgba(255, 247, 243, 0.92);
}

.plan-task__main {
  min-width: 0;
  flex: 1;
}

.plan-task__title {
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 800;
}

.plan-task__meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.plan-task__action {
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
  white-space: nowrap;
}

.resume-card__body {
  display: grid;
  grid-template-columns: 200rpx minmax(0, 1fr);
  gap: 20rpx;
  margin-top: 22rpx;
}

.resume-card__cover {
  width: 200rpx;
  height: 260rpx;
  border-radius: 28rpx;
  background: #fff0e7;
}

.resume-card__main {
  min-width: 0;
}

.resume-card__badges,
.course-track-card__badges {
  display: flex;
  gap: 10rpx;
  flex-wrap: wrap;
}

.resume-card__badge,
.course-track-card__badge {
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 20rpx;
  font-weight: 800;
}

.resume-card__badge--soft,
.course-track-card__badge--soft {
  background: #fff2ea;
  color: #9f8475;
}

.resume-card__course {
  margin-top: 16rpx;
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 900;
  line-height: 1.38;
}

.resume-card__meta {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.resume-progress,
.course-track-progress {
  margin-top: 20rpx;
  padding: 20rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.resume-progress__head,
.resume-progress__foot,
.course-track-progress__head,
.course-track-progress__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.resume-progress__track,
.course-track-progress__track {
  overflow: hidden;
  height: 14rpx;
  margin-top: 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
}

.resume-progress__fill,
.course-track-progress__fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #ff8e5c, var(--wy-accent));
}

.resume-progress__foot,
.course-track-progress__foot {
  margin-top: 12rpx;
}

.resume-progress__foot text:first-child,
.course-track-progress__foot text:first-child {
  flex: 1;
  min-width: 0;
  color: var(--wy-ink);
  font-weight: 700;
}

.course-track-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
  margin-top: 22rpx;
}

.course-track-card {
  display: grid;
  grid-template-columns: 168rpx minmax(0, 1fr);
  gap: 18rpx;
  padding: 18rpx;
  border-radius: 28rpx;
  background: #fffaf7;
}

.course-track-card__cover {
  width: 168rpx;
  height: 220rpx;
  border-radius: 24rpx;
  background: #fff0e7;
}

.course-track-card__main {
  min-width: 0;
}

.course-track-card__title {
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 900;
  line-height: 1.38;
}

.course-track-card__meta {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.course-track-card__actions {
  display: flex;
  gap: 12rpx;
  margin-top: 18rpx;
}

.course-track-card__btn {
  flex: 1;
  min-height: 78rpx;
  font-size: 24rpx;
  line-height: 78rpx;
}
</style>
