<template>
  <view class="learn-plan-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="学习计划加载中" description="正在同步本周目标、提醒设置和稍后学队列。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="学习计划加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadPlan">重新加载</button>
          <button class="secondary-btn" @tap="goCourseList">去选课</button>
        </template>
      </StatePanel>

      <view v-else-if="plan" class="fade-up">
        <PageHero title="学习计划" subtitle="把每周目标、提醒设置和稍后学队列统一收在这里。" />

        <view class="plan-overview-card">
          <view class="plan-overview-card__badge">PLAN BOARD</view>
          <view class="plan-overview-card__title">今天照着计划继续往前走</view>
          <view class="plan-overview-card__subtitle">
            本周已学 {{ plan.weekLearnedMinutes }} 分钟，距离目标还差 {{ plan.remainingMinutes }} 分钟。
          </view>
          <view class="plan-overview-stats">
            <view class="plan-overview-stat">
              <text class="plan-overview-stat__value">{{ plan.weeklyTargetMinutes }}</text>
              <text class="plan-overview-stat__label">周目标(分)</text>
            </view>
            <view class="plan-overview-stat">
              <text class="plan-overview-stat__value">{{ plan.todayLearnMinutes }}</text>
              <text class="plan-overview-stat__label">今日已学(分)</text>
            </view>
            <view class="plan-overview-stat">
              <text class="plan-overview-stat__value">{{ plan.todaySuggestedMinutes }}</text>
              <text class="plan-overview-stat__label">今日建议(分)</text>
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
              <text>剩余 {{ plan.remainingDays }} 天</text>
            </view>
          </view>
        </view>

        <view class="settings-card">
          <view class="section-head">
            <view>
              <view class="section-kicker">SETTINGS</view>
              <view class="section-title">目标与提醒</view>
            </view>
          </view>

          <view class="form-block">
            <view class="form-label">每周学习目标</view>
            <view class="preset-list">
              <button
                v-for="minutes in presetTargets"
                :key="minutes"
                class="preset-btn"
                :class="{ 'preset-btn--active': Number(targetInput) === minutes }"
                @tap="targetInput = String(minutes)"
              >
                {{ minutes }} 分
              </button>
            </view>
            <input v-model="targetInput" class="number-input" type="number" placeholder="例如 240" />
          </view>

          <view class="form-block">
            <view class="form-row">
              <view>
                <view class="form-label">学习提醒</view>
                <view class="form-hint">先保存提醒时间，后续可以按这个节奏把用户拉回来。</view>
              </view>
              <switch :checked="reminderEnabled" color="#fb544f" @change="handleReminderSwitch" />
            </view>

            <picker mode="time" :value="reminderTime" @change="handleReminderTimeChange">
              <view class="time-picker" :class="{ 'time-picker--disabled': !reminderEnabled }">
                <text>{{ reminderEnabled ? `每天 ${reminderTime}` : '提醒未开启' }}</text>
                <text>›</text>
              </view>
            </picker>
          </view>

          <button class="primary-btn settings-save-btn" :disabled="saving" @tap="saveSettings">
            {{ saving ? '保存中' : '保存设置' }}
          </button>
        </view>

        <view class="queue-card">
          <view class="section-head">
            <view>
              <view class="section-kicker">QUEUE</view>
              <view class="section-title">稍后学队列</view>
            </view>
            <text class="queue-count">{{ plan.queueCount }} 门</text>
          </view>

          <view v-if="plan.todayPlan.length" class="today-plan-strip">
            <view class="today-plan-strip__title">今日推荐顺序</view>
            <view class="today-plan-strip__list">
              <view
                v-for="item in plan.todayPlan"
                :key="`${item.courseId}-${item.sourceLabel}`"
                class="today-plan-chip"
                @tap="openPlanCourse(item)"
              >
                <text class="today-plan-chip__label">{{ item.sourceLabel }}</text>
                <text class="today-plan-chip__text">{{ item.title }}</text>
              </view>
            </view>
          </view>

          <view v-if="plan.queue.length" class="queue-list">
            <view v-for="item in plan.queue" :key="item.courseId" class="queue-item">
              <image class="queue-item__cover" :src="resolveCourseImage(item.coverUrl)" mode="aspectFill" />
              <view class="queue-item__main">
                <view class="queue-item__badges">
                  <text class="queue-item__badge">{{ item.contentForm }}</text>
                  <text class="queue-item__badge queue-item__badge--soft">{{ item.owned ? '可学习' : '待购买' }}</text>
                </view>
                <view class="queue-item__title">{{ item.title }}</view>
                <view class="queue-item__meta">{{ item.teacherName }} · {{ item.lessonCount }} 节</view>
                <view class="queue-item__progress">
                  <view class="queue-item__progress-head">
                    <text>总进度</text>
                    <text>{{ formatProgressPercent(item.overallProgressPercentDecimal || item.overallProgressPercent) }}</text>
                  </view>
                  <view class="queue-item__progress-track">
                    <view class="queue-item__progress-fill" :style="{ width: `${clampPercent(item.overallProgressPercentDecimal || item.overallProgressPercent)}%` }" />
                  </view>
                </view>
                <view class="queue-item__foot">
                  <text>{{ item.continueLessonTitle || '等待开始第一节课' }}</text>
                  <text>{{ formatDateTimeLabel(item.queuedAt) }}</text>
                </view>
                <view class="queue-item__actions">
                  <button class="ghost-btn queue-item__btn" @tap="pinCourse(item.courseId)">置顶</button>
                  <button class="secondary-btn queue-item__btn" @tap="removeCourse(item.courseId)">移出</button>
                  <button class="primary-btn queue-item__btn" @tap="openPlanCourse(item)">
                    {{ item.continueLessonId ? '继续学习' : '打开课程' }}
                  </button>
                </view>
              </view>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="稍后学队列还是空的"
            description="从课程详情把想学的内容先放进队列，下次回来就不用重新搜。"
          >
            <template #actions>
              <button class="primary-btn" @tap="goCourseList">去选课</button>
            </template>
          </StatePanel>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import {
  getLearningPlan,
  pinLearningQueueCourse,
  removeLearningQueueCourse,
  updateLearningPlanSettings,
} from '@/api/learn'
import { ApiError } from '@/api/http'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { LearningPlanCourseItem, LearningPlanOverview } from '@/types/api'
import { useAuthStore } from '@/stores/auth'
import { resolveImageUrl } from '@/utils/media'

const authStore = useAuthStore()
const presetTargets = [90, 180, 300, 420]

const loading = ref(true)
const saving = ref(false)
const errorMsg = ref('')
const plan = ref<LearningPlanOverview | null>(null)
const targetInput = ref('')
const reminderEnabled = ref(false)
const reminderTime = ref('20:00')

onShow(() => {
  if (!authStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  loadPlan()
})

async function loadPlan() {
  loading.value = true
  errorMsg.value = ''
  try {
    const response = await getLearningPlan()
    plan.value = response
    hydrateForm(response)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '学习计划加载失败'
  } finally {
    loading.value = false
  }
}

function hydrateForm(value: LearningPlanOverview) {
  targetInput.value = String(value.weeklyTargetMinutes || 180)
  reminderEnabled.value = value.reminderEnabled
  reminderTime.value = value.reminderTime || '20:00'
}

function handleReminderSwitch(event: any) {
  reminderEnabled.value = !!event.detail?.value
}

function handleReminderTimeChange(event: any) {
  reminderTime.value = event.detail?.value || reminderTime.value
}

async function saveSettings() {
  if (saving.value) {
    return
  }
  const weeklyTargetMinutes = Math.max(30, Number(targetInput.value || 0))
  if (!weeklyTargetMinutes) {
    uni.showToast({ title: '请先填写每周目标', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const response = await updateLearningPlanSettings({
      weeklyTargetMinutes,
      reminderEnabled: reminderEnabled.value,
      reminderTime: reminderTime.value,
    })
    plan.value = response
    hydrateForm(response)
    uni.showToast({ title: '学习计划已保存', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '保存失败', icon: 'none' })
  } finally {
    saving.value = false
  }
}

async function pinCourse(courseId: number) {
  try {
    await pinLearningQueueCourse(courseId)
    await loadPlan()
    uni.showToast({ title: '已置顶到队列前面', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '置顶失败', icon: 'none' })
  }
}

async function removeCourse(courseId: number) {
  try {
    await removeLearningQueueCourse(courseId)
    await loadPlan()
    uni.showToast({ title: '已移出稍后学', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '移除失败', icon: 'none' })
  }
}

function openPlanCourse(item: LearningPlanCourseItem) {
  if (item.continueLessonId) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${item.courseId}&lessonId=${item.continueLessonId}` })
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${item.courseId}` })
}

function goCourseList() {
  uni.reLaunch({ url: '/pages/course/list' })
}

function formatDateTimeLabel(value: string | null) {
  if (!value) {
    return '刚加入'
  }
  return value.replace('T', ' ').slice(5, 16)
}

function formatProgressPercent(value: number) {
  const safeValue = clampPercent(value)
  const truncated = Math.floor(safeValue * 10) / 10
  return Number.isInteger(truncated) ? `${truncated}%` : `${truncated.toFixed(1)}%`
}

function clampPercent(value: number) {
  return Math.max(0, Math.min(100, Number.isFinite(value) ? value : 0))
}

function resolveCourseImage(src: string) {
  return resolveImageUrl(src, 'image')
}
</script>

<style scoped lang="scss">
.learn-plan-page {
  min-height: 100vh;
}

.plan-overview-card,
.settings-card,
.queue-card {
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow-soft);
}

.settings-card,
.queue-card {
  margin-top: 24rpx;
}

.plan-overview-card {
  overflow: hidden;
  background:
    radial-gradient(circle at 80% 18%, rgba(255, 210, 150, 0.22), transparent 18%),
    linear-gradient(135deg, #ff9068 0%, var(--wy-accent) 58%, #f65250 100%);
  box-shadow: 0 28rpx 72rpx rgba(251, 84, 79, 0.2);
}

.plan-overview-card__badge {
  display: inline-flex;
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  color: #fff7f1;
  font-size: 20rpx;
  font-weight: 800;
  letter-spacing: 1rpx;
}

.plan-overview-card__title {
  margin-top: 18rpx;
  color: #ffffff;
  font-size: 46rpx;
  font-weight: 900;
  line-height: 1.12;
}

.plan-overview-card__subtitle {
  margin-top: 14rpx;
  color: rgba(255, 248, 242, 0.9);
  font-size: 24rpx;
  line-height: 1.65;
}

.plan-overview-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
  margin-top: 24rpx;
}

.plan-overview-stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.14);
}

.plan-overview-stat__value {
  display: block;
  color: #fff;
  font-size: 34rpx;
  font-weight: 900;
}

.plan-overview-stat__label {
  display: block;
  margin-top: 8rpx;
  color: rgba(255, 248, 242, 0.9);
  font-size: 20rpx;
}

.plan-progress {
  margin-top: 24rpx;
  padding: 20rpx 22rpx;
  border-radius: 26rpx;
  background: rgba(255, 255, 255, 0.16);
}

.plan-progress__head,
.plan-progress__foot,
.form-row,
.section-head,
.queue-item__progress-head,
.queue-item__foot,
.queue-item__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
}

.plan-progress__head,
.plan-progress__foot {
  color: rgba(255, 248, 242, 0.92);
  font-size: 22rpx;
}

.plan-progress__track,
.queue-item__progress-track {
  overflow: hidden;
  height: 14rpx;
  margin-top: 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.22);
}

.plan-progress__fill,
.queue-item__progress-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #ffd49f, #fff3dc);
}

.plan-progress__foot {
  margin-top: 12rpx;
}

.section-kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.section-title,
.today-plan-strip__title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.today-plan-strip__title {
  font-size: 26rpx;
}

.form-block {
  margin-top: 22rpx;
}

.form-label {
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 800;
}

.form-hint {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.6;
}

.preset-list,
.today-plan-strip__list,
.queue-item__badges {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}

.preset-list,
.today-plan-strip {
  margin-top: 16rpx;
}

.preset-btn,
.queue-item__badge,
.today-plan-chip__label {
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
}

.preset-btn--active {
  background: var(--wy-accent);
  color: #fff;
}

.number-input,
.time-picker {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 84rpx;
  margin-top: 16rpx;
  padding: 0 22rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 24rpx;
  background: #fffaf7;
  color: var(--wy-ink);
  font-size: 26rpx;
}

.time-picker--disabled {
  opacity: 0.6;
}

.settings-save-btn {
  margin-top: 22rpx;
}

.today-plan-chip {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 14rpx 18rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.today-plan-chip__text {
  color: var(--wy-ink);
  font-size: 23rpx;
  font-weight: 700;
}

.queue-count {
  color: var(--wy-muted);
  font-size: 23rpx;
  font-weight: 700;
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  margin-top: 22rpx;
}

.queue-item {
  display: grid;
  grid-template-columns: 172rpx minmax(0, 1fr);
  gap: 18rpx;
  padding: 18rpx;
  border-radius: 28rpx;
  background: #fffaf7;
}

.queue-item__cover {
  width: 172rpx;
  height: 220rpx;
  border-radius: 22rpx;
  background: #fff0e7;
}

.queue-item__main {
  min-width: 0;
}

.queue-item__badge--soft {
  background: #fff2ea;
  color: #9f8475;
}

.queue-item__title {
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 900;
  line-height: 1.38;
}

.queue-item__meta,
.queue-item__progress-head,
.queue-item__foot {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.queue-item__progress {
  margin-top: 16rpx;
  padding: 18rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.82);
}

.queue-item__progress-track {
  margin-top: 12rpx;
  background: rgba(251, 84, 79, 0.1);
}

.queue-item__progress-fill {
  background: linear-gradient(90deg, #ff8e5c, var(--wy-accent));
}

.queue-item__foot {
  margin-top: 12rpx;
}

.queue-item__foot text:first-child {
  flex: 1;
  min-width: 0;
  color: var(--wy-ink);
  font-weight: 700;
}

.queue-item__actions {
  margin-top: 18rpx;
}

.queue-item__btn {
  flex: 1;
  min-height: 74rpx;
  font-size: 23rpx;
  line-height: 74rpx;
}
</style>
