<template>
  <view class="checkin-page">
    <view class="page-shell">
      <PageHero title="学习打卡" subtitle="每日学习，积跬步以至千里" />

      <StatePanel v-if="loading" tone="loading" title="加载打卡数据" description="正在同步你的签到记录。" />

      <StatePanel v-else-if="errorMsg" tone="error" title="打卡数据加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadData">重新加载</button>
        </template>
      </StatePanel>

      <view v-else class="checkin-content fade-up">
        <view class="stats-row">
          <view class="stat-card">
            <view class="stat-value accent">{{ streakDays }}</view>
            <view class="stat-label">连续打卡 (天)</view>
          </view>
          <view class="stat-card">
            <view class="stat-value">{{ totalDays }}</view>
            <view class="stat-label">累计打卡 (天)</view>
          </view>
          <view class="stat-card">
            <view class="stat-value" :class="{ today: checkedInToday }">{{ checkedInToday ? '已打卡' : '未打卡' }}</view>
            <view class="stat-label">今日状态</view>
          </view>
        </view>

        <view class="calendar-section">
          <view class="section-header">
            <text class="section-title">签到日历</text>
            <text class="section-sub">近 60 天</text>
          </view>

          <view class="calendar-legend">
            <text class="legend-label">少</text>
            <view class="legend-cell color-0" />
            <view class="legend-cell color-1" />
            <view class="legend-cell color-2" />
            <view class="legend-cell color-3" />
            <view class="legend-cell color-4" />
            <text class="legend-label">多</text>
          </view>

          <view class="calendar-grid">
            <view class="month-toolbar">
              <text class="month-label">{{ visibleMonthLabel }}</text>
              <view class="month-actions">
                <view class="month-nav" :class="{ disabled: !canGoPrevMonth }" @tap="goPrevMonth">
                  <text class="month-nav-icon">▲</text>
                </view>
                <view class="month-nav" :class="{ disabled: !canGoNextMonth }" @tap="goNextMonth">
                  <text class="month-nav-icon">▼</text>
                </view>
              </view>
            </view>
            <view class="weekday-row">
              <text v-for="label in weekdayLabels" :key="label" class="weekday-label">{{ label }}</text>
            </view>
            <view class="calendar-body">
              <view
                v-for="(cell, index) in calendarCells"
                :key="index"
                class="day-cell"
                :class="cell.classes"
                @tap="cell.day && showDayDetail(cell.day)"
              >
                <text class="day-number">{{ cell.dayOfMonth }}</text>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getCheckinCalendar, getCheckinStatus } from '@/api/checkin'
import PageHero from '@/components/ui/PageHero.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import type { CalendarDay } from '@/types/api'

const weekdayLabels = ['一', '二', '三', '四', '五', '六', '日']

const loading = ref(true)
const errorMsg = ref('')
const checkedInToday = ref(false)
const streakDays = ref(0)
const totalDays = ref(0)
const calendarDays = ref<CalendarDay[]>([])

type CalendarCell = {
  day: CalendarDay | null
  date: string
  dayOfMonth: string
  classes: string[]
}

const calendarDayMap = computed(() => {
  return new Map(calendarDays.value.map((day) => [day.date, day]))
})

const monthKeys = computed(() => {
  if (!calendarDays.value.length) return []
  return buildMonthKeys(calendarDays.value[0].date, calendarDays.value[calendarDays.value.length - 1].date)
})

const currentMonthKey = ref('')

const currentMonthIndex = computed(() => monthKeys.value.indexOf(currentMonthKey.value))
const canGoPrevMonth = computed(() => currentMonthIndex.value > 0)
const canGoNextMonth = computed(() => currentMonthIndex.value >= 0 && currentMonthIndex.value < monthKeys.value.length - 1)

const visibleMonthDate = computed(() => {
  if (!currentMonthKey.value) return null
  return parseMonthKey(currentMonthKey.value)
})

const visibleMonthLabel = computed(() => {
  if (!visibleMonthDate.value) return ''
  return `${visibleMonthDate.value.getFullYear()}年${visibleMonthDate.value.getMonth() + 1}月`
})

const calendarCells = computed<CalendarCell[]>(() => {
  if (!visibleMonthDate.value) return []

  const cells: CalendarCell[] = []
  const monthStart = startOfMonth(visibleMonthDate.value)
  const monthEnd = endOfMonth(visibleMonthDate.value)
  const gridStart = startOfWeek(monthStart)
  const gridEnd = endOfWeek(monthEnd)

  for (let cursor = new Date(gridStart); cursor <= gridEnd; cursor = addDays(cursor, 1)) {
    const date = formatDate(cursor)
    const day = calendarDayMap.value.get(date) ?? null
    const classes = [colorClass(day?.learnSeconds ?? 0)]

    if (!isSameMonth(cursor, monthStart)) {
      classes.push('is-adjacent')
    }
    if (day?.isToday) {
      classes.push('is-today')
    }
    if (!day) {
      classes.push('is-outside-range')
    }

    cells.push({
      day,
      date,
      dayOfMonth: String(cursor.getDate()),
      classes,
    })
  }

  return cells
})

onShow(loadData)

async function loadData() {
  loading.value = true
  errorMsg.value = ''
  try {
    const [status, calendar] = await Promise.all([getCheckinStatus(), getCheckinCalendar()])
    checkedInToday.value = status.checkedInToday
    streakDays.value = status.streakDays
    totalDays.value = status.totalDays
    calendarDays.value = calendar.days
    const latestDate = calendar.days[calendar.days.length - 1]?.date ?? ''
    const fallbackMonthKey = latestDate ? getMonthKey(latestDate) : ''
    if (!monthKeys.value.includes(currentMonthKey.value)) {
      currentMonthKey.value = fallbackMonthKey
    }
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '打卡数据加载失败'
  } finally {
    loading.value = false
  }
}

function showDayDetail(day: CalendarDay) {
  if (day.learnSeconds <= 0) return
  const dateStr = day.date
  const minutes = Math.floor(day.learnSeconds / 60)
  const seconds = day.learnSeconds % 60
  const timeStr = minutes > 0 ? `${minutes} 分 ${seconds} 秒` : `${seconds} 秒`
  uni.showToast({
    title: `${dateStr}\n学习 ${timeStr}`,
    icon: 'none',
    duration: 2000,
  })
}

function colorClass(learnSeconds: number): string {
  if (learnSeconds <= 0) return 'color-0'
  if (learnSeconds <= 600) return 'color-1'
  if (learnSeconds <= 1800) return 'color-2'
  if (learnSeconds <= 3600) return 'color-3'
  return 'color-4'
}

function goPrevMonth() {
  if (!canGoPrevMonth.value) return
  currentMonthKey.value = monthKeys.value[currentMonthIndex.value - 1]
}

function goNextMonth() {
  if (!canGoNextMonth.value) return
  currentMonthKey.value = monthKeys.value[currentMonthIndex.value + 1]
}

function parseDateParts(date: string): Date {
  const [year, month, day] = date.split('-').map(Number)
  return new Date(year, month - 1, day)
}

function parseMonthKey(monthKey: string): Date {
  const [year, month] = monthKey.split('-').map(Number)
  return new Date(year, month - 1, 1)
}

function getMonthKey(date: string): string {
  const parsed = parseDateParts(date)
  return `${parsed.getFullYear()}-${String(parsed.getMonth() + 1).padStart(2, '0')}`
}

function buildMonthKeys(startDate: string, endDate: string): string[] {
  const keys: string[] = []
  let cursor = startOfMonth(parseDateParts(startDate))
  const lastMonth = startOfMonth(parseDateParts(endDate))

  while (cursor <= lastMonth) {
    keys.push(`${cursor.getFullYear()}-${String(cursor.getMonth() + 1).padStart(2, '0')}`)
    cursor = new Date(cursor.getFullYear(), cursor.getMonth() + 1, 1)
  }

  return keys
}

function startOfMonth(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), 1)
}

function endOfMonth(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth() + 1, 0)
}

function startOfWeek(date: Date): Date {
  const weekday = date.getDay()
  const offset = weekday === 0 ? -6 : 1 - weekday
  return addDays(date, offset)
}

function endOfWeek(date: Date): Date {
  const weekday = date.getDay()
  const offset = weekday === 0 ? 0 : 7 - weekday
  return addDays(date, offset)
}

function addDays(date: Date, amount: number): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + amount)
}

function formatDate(date: Date): string {
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, '0'),
    String(date.getDate()).padStart(2, '0'),
  ].join('-')
}

function isSameMonth(left: Date, right: Date): boolean {
  return left.getFullYear() === right.getFullYear() && left.getMonth() === right.getMonth()
}
</script>

<style scoped lang="scss">
.checkin-page {
  min-height: 100vh;
}

.checkin-content {
  display: flex;
  flex-direction: column;
  gap: 32rpx;
}

.stats-row {
  display: flex;
  gap: 16rpx;
}

.stat-card {
  flex: 1;
  text-align: center;
  padding: 28rpx 16rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1rpx solid var(--wy-line);
  box-shadow: var(--wy-shadow);
}

.stat-value {
  font-size: 44rpx;
  font-weight: 800;
  color: var(--wy-ink);
  line-height: 1.2;
}

.stat-value.accent {
  color: #216e39;
}

.stat-value.today {
  color: #30a14e;
  font-size: 34rpx;
}

.stat-label {
  margin-top: 8rpx;
  font-size: 24rpx;
  color: var(--wy-muted);
}

.calendar-section {
  padding: 28rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1rpx solid var(--wy-line);
  box-shadow: var(--wy-shadow);
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 20rpx;
}

.section-title {
  font-size: 30rpx;
  font-weight: 700;
}

.section-sub {
  font-size: 24rpx;
  color: var(--wy-muted);
}

.calendar-legend {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6rpx;
  margin-bottom: 16rpx;
}

.legend-label {
  font-size: 22rpx;
  color: var(--wy-muted);
}

.legend-cell {
  width: 28rpx;
  height: 28rpx;
  border-radius: 6rpx;
}

.calendar-grid {
  display: flex;
  flex-direction: column;
}

.month-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18rpx;
}

.month-label {
  font-size: 34rpx;
  font-weight: 700;
  color: var(--wy-ink);
}

.month-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.month-nav {
  width: 48rpx;
  height: 48rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f2f4f7;
}

.month-nav.disabled {
  opacity: 0.35;
}

.month-nav-icon {
  font-size: 18rpx;
  color: #667085;
  line-height: 1;
}

.weekday-row {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 6rpx;
  margin-bottom: 8rpx;
}

.weekday-label {
  text-align: center;
  font-size: 22rpx;
  color: var(--wy-muted);
  padding: 4rpx 0;
}

.calendar-body {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 6rpx;
}

.day-cell {
  aspect-ratio: 1;
  border-radius: 8rpx;
  display: flex;
  align-items: flex-start;
  justify-content: flex-end;
  padding: 10rpx;
  box-sizing: border-box;
  transition: transform 0.15s;
}

.day-cell:active {
  transform: scale(0.9);
}

.day-cell.is-today {
  border: 2rpx solid #333;
}

.day-cell.is-adjacent {
  opacity: 0.58;
}

.day-cell.is-outside-range {
  background: #f3f4f6;
}

.day-number {
  font-size: 22rpx;
  line-height: 1;
  color: #4b5563;
}

.day-cell.color-0 {
  background: #ebedf0;
}
.day-cell.color-1 {
  background: #9be9a8;
}
.day-cell.color-2 {
  background: #40c463;
}
.day-cell.color-3 {
  background: #30a14e;
}
.day-cell.color-4 {
  background: #216e39;
}

.day-cell.color-2 .day-number,
.day-cell.color-3 .day-number,
.day-cell.color-4 .day-number {
  color: #ffffff;
}
</style>
