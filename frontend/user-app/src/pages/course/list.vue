<template>
  <view class="course-list-page">
    <view class="list-shell">
      <PrimaryTopBar
        v-model="keyword"
        class="fade-up"
        :cart-count="cartCount"
        home-enabled
        placeholder="搜索课程、老师、专场"
        @home="goHome"
        @search="reloadList"
        @cart="openCart"
      />

      <!-- <view class="list-intro fade-up">
        <view class="list-intro__kicker">COURSE MARKET</view>
        <view class="list-intro__title">{{ selectedCategoryName }}</view> -->
        <!-- <view class="list-intro__subtitle">{{ resultSummary }}</view> -->
      <!-- </view> -->

      <view class="fade-up">
        <view class="primary-tab-shell" :class="{ 'primary-tab-shell--scrollable': isPrimaryTabScrollable }">
          <scroll-view
            scroll-x
            class="primary-tab-scroll"
            show-scrollbar="false"
            :scroll-left="primaryTabScrollLeft"
            :scroll-with-animation="true"
            @scroll="handlePrimaryTabScroll"
          >
            <view class="primary-tab-row">
              <view
                v-for="item in categories"
                :key="item.id"
                class="primary-tab"
                :class="{ active: selectedCategoryId === item.id }"
                @tap="selectCategory(item.id)"
              >
                {{ item.name }}
              </view>
            </view>
          </scroll-view>

          <view
            v-if="isPrimaryTabScrollable"
            class="primary-tab-shell__fade"
            :class="{ 'primary-tab-shell__fade--hidden': !showPrimaryTabRightMask }"
          />

          <view v-if="isPrimaryTabScrollable" class="primary-tab-indicator" aria-hidden="true">
            <view class="primary-tab-indicator__track">
              <view class="primary-tab-indicator__thumb" :style="primaryTabThumbStyle" />
            </view>
          </view>
        </view>

        <scroll-view scroll-x class="secondary-tab-scroll" show-scrollbar="false">
          <view class="secondary-tab-row">
            <view
              v-for="item in contentFilters"
              :key="item.value"
              class="secondary-tab"
              :class="{ active: selectedContentType === item.value }"
              @tap="changeContentFilter(item.value)"
            >
              {{ item.label }}
            </view>
          </view>
        </scroll-view>

        <StatePanel
          v-if="loading && !displayCourses.length"
          tone="loading"
          title="正在加载课程列表"
          description="分类、筛选和课程结果正在同步。"
        >
          <template #actions>
            <button class="secondary-btn" disabled>加载中</button>
          </template>
        </StatePanel>

        <StatePanel
          v-else-if="errorMsg && !displayCourses.length"
          tone="error"
          title="课程列表加载失败"
          :description="errorMsg"
        >
          <template #actions>
            <button class="primary-btn" @tap="reloadList">重新加载</button>
          </template>
        </StatePanel>

        <view v-else class="list-panel">
          <view v-if="showSortMenu" class="sort-menu-mask" @tap="closeSortMenu" />

          <view class="result-bar">
            <text class="result-bar__label">共找到 {{ total }} 门课程</text>
            <view class="result-bar__sort">
              <view
                class="result-bar__sort-trigger"
                :class="{ active: showSortMenu }"
                @tap.stop="toggleSortMenu"
              >
                <text class="result-bar__hint">{{ sortText }}</text>
                <view class="result-bar__sort-arrow" :class="{ active: showSortMenu }" />
              </view>

              <view v-if="showSortMenu" class="result-bar__sort-menu">
                <view
                  v-for="item in sortMenuOptions"
                  :key="item.value"
                  class="result-bar__sort-option"
                  @tap.stop="selectSortOption(item.value)"
                >
                  {{ item.label }}
                </view>
              </view>
            </view>
          </view>

          <StatePanel
            v-if="!displayCourses.length"
            tone="empty"
            title="当前筛选下没有课程"
            description="可以切换分类、内容类型，或者修改搜索关键词。"
          >
            <template #actions>
              <button class="secondary-btn" @tap="goHome">返回首页</button>
            </template>
          </StatePanel>

          <template v-else>
            <view class="course-list">
              <CourseCard
                v-for="item in displayCourses"
                :key="item.id"
                :course="item"
                variant="list"
                @select="goDetail(item.id)"
              />
            </view>

            <view class="paging-note">{{ loadMoreText }}</view>
          </template>
        </view>
      </view>
    </view>

    <BottomNavBar active="home" />
  </view>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { onHide, onLoad, onPullDownRefresh, onReachBottom, onShow, onUnload } from '@dcloudio/uni-app'
import { getCourseHome, getCourseList } from '@/api/course'
import { getCartItems } from '@/api/order'
import { ApiError } from '@/api/http'
import CourseCard from '@/components/course/CourseCard.vue'
import BottomNavBar from '@/components/navigation/BottomNavBar.vue'
import PrimaryTopBar from '@/components/navigation/PrimaryTopBar.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import { ACCESS_TOKEN_KEY } from '@/constants/storage'
import type { CourseCard as CourseCardItem, CourseCategory } from '@/types/api'

type CourseSort = 'new' | 'hot' | 'priceAsc' | 'priceDesc' | 'free'

const categories = ref<CourseCategory[]>([])
const courses = ref<CourseCardItem[]>([])
const keyword = ref('')
const selectedCategoryId = ref(0)
const selectedContentType = ref<'ALL' | 'TEXT' | 'VIDEO' | 'AUDIO'>('ALL')
const sort = ref<CourseSort>('new')
const page = ref(1)
const pageSize = 10
const total = ref(0)
const loading = ref(true)
const loadingMore = ref(false)
const errorMsg = ref('')
const cartCount = ref(0)
const showSortMenu = ref(false)
const primaryTabScrollLeft = ref(0)
const primaryTabViewportWidth = ref(0)
const primaryTabContentWidth = ref(0)
const isPrimaryTabScrollable = ref(false)
const hasPlayedPrimaryTabHint = ref(false)
let listRequestSeq = 0
let primaryTabHintStartTimer: ReturnType<typeof setTimeout> | null = null
let primaryTabHintReturnTimer: ReturnType<typeof setTimeout> | null = null
let primaryTabHintCleanupTimer: ReturnType<typeof setTimeout> | null = null

const contentFilters = [
  { label: '全部', value: 'ALL' as const },
  { label: '图文', value: 'TEXT' as const },
  { label: '视频', value: 'VIDEO' as const },
  { label: '音频', value: 'AUDIO' as const },
]

const sortFilters = [
  { label: '最新上架', value: 'new' as const },
  { label: '热门优先', value: 'hot' as const },
  { label: '低价优先', value: 'priceAsc' as const },
  { label: '免费课程', value: 'free' as const },
  { label: '高价优先', value: 'priceDesc' as const },
]

const loadMoreText = computed(() => {
  if (loadingMore.value) {
    return '正在加载更多课程...'
  }
  if (!displayCourses.value.length) {
    return ''
  }
  return courses.value.length >= total.value ? '已经到底了' : '继续上拉加载更多'
})

const displayCourses = computed(() => courses.value)

const selectedCategoryName = computed(() => {
  return categories.value.find((item) => item.id === selectedCategoryId.value)?.name || '全部课程'
})

const resultSummary = computed(() => {
  const keywordText = keyword.value ? `“${keyword.value}”相关` : `${selectedCategoryName.value}方向`
  return `${keywordText}课程都统一采用暖白内容卡风格，方便快速筛选和比较。`
})

const sortText = computed(() => {
  return sortFilters.find((item) => item.value === sort.value)?.label || '最新上架'
})

const sortMenuOptions = computed(() => {
  return sortFilters.filter((item) => item.value !== sort.value)
})

const primaryTabScrollMax = computed(() => {
  return Math.max(primaryTabContentWidth.value - primaryTabViewportWidth.value, 0)
})

const primaryTabScrollProgress = computed(() => {
  if (!primaryTabScrollMax.value) {
    return 0
  }
  return Math.min(primaryTabScrollLeft.value / primaryTabScrollMax.value, 1)
})

const showPrimaryTabRightMask = computed(() => {
  return isPrimaryTabScrollable.value && primaryTabScrollLeft.value < primaryTabScrollMax.value - 4
})

const primaryTabThumbStyle = computed(() => {
  if (!isPrimaryTabScrollable.value || !primaryTabContentWidth.value) {
    return {}
  }
  const widthPercent = Math.min(
    100,
    Math.max(24, (primaryTabViewportWidth.value / primaryTabContentWidth.value) * 100),
  )
  const leftPercent = (100 - widthPercent) * primaryTabScrollProgress.value
  return {
    width: `${widthPercent}%`,
    left: `${leftPercent}%`,
  }
})

onLoad(async (query) => {
  keyword.value = typeof query?.keyword === 'string' ? decodeURIComponent(query.keyword) : ''
  selectedCategoryId.value = Number(query?.categoryId || 0)
  await loadCategories()
  await loadCartCount()
  await fetchList(true)
})

onShow(() => {
  loadCartCount()
  void syncPrimaryTabAffordance()
})

onPullDownRefresh(async () => {
  try {
    await loadCategories()
    await loadCartCount()
    await fetchList(true)
  } finally {
    uni.stopPullDownRefresh()
  }
})

onReachBottom(async () => {
  if (loading.value || loadingMore.value || courses.value.length >= total.value) {
    return
  }
  await fetchList(false)
})

async function loadCategories() {
  try {
    const home = await getCourseHome()
    categories.value = home.categories
    const hasSelectedCategory = categories.value.some((item) => item.id === selectedCategoryId.value)
    if (!hasSelectedCategory && categories.value.length) {
      selectedCategoryId.value = categories.value[0].id
    }
  } catch {
    categories.value = []
  }
  await syncPrimaryTabAffordance()
}

async function reloadList() {
  await fetchList(true)
}

async function fetchList(reset: boolean) {
  const requestSeq = ++listRequestSeq
  if (reset) {
    page.value = 1
    courses.value = []
    total.value = 0
    loading.value = true
    errorMsg.value = ''
  } else {
    loadingMore.value = true
  }
  if (!selectedCategoryId.value) {
    if (requestSeq === listRequestSeq) {
      loading.value = false
      loadingMore.value = false
    }
    return
  }
  try {
    const result = await getCourseList({
      categoryId: selectedCategoryId.value || undefined,
      contentType: selectedContentType.value,
      keyword: keyword.value || undefined,
      sort: sort.value,
      page: page.value,
      pageSize,
    })
    if (requestSeq !== listRequestSeq) {
      return
    }
    total.value = result.total
    courses.value = reset ? result.list : courses.value.concat(result.list)
    if (courses.value.length < total.value) {
      page.value += 1
    }
  } catch (error) {
    if (requestSeq === listRequestSeq) {
      errorMsg.value = error instanceof ApiError ? error.message : '课程列表加载失败'
    }
  } finally {
    if (requestSeq === listRequestSeq) {
      loading.value = false
      loadingMore.value = false
    }
  }
}

function selectCategory(categoryId: number) {
  if (selectedCategoryId.value === categoryId) {
    return
  }
  closeSortMenu()
  selectedCategoryId.value = categoryId
  courses.value = []
  reloadList()
}

function changeContentFilter(value: 'ALL' | 'TEXT' | 'VIDEO' | 'AUDIO') {
  if (selectedContentType.value === value) {
    return
  }
  closeSortMenu()
  selectedContentType.value = value
  courses.value = []
  reloadList()
}

function toggleSortMenu() {
  showSortMenu.value = !showSortMenu.value
}

function closeSortMenu() {
  showSortMenu.value = false
}

function selectSortOption(value: CourseSort) {
  changeSort(value)
}

function changeSort(value: CourseSort) {
  closeSortMenu()
  if (sort.value === value) {
    return
  }
  sort.value = value
  courses.value = []
  reloadList()
}

function goDetail(courseId: number) {
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId}` })
}

function goHome() {
  uni.reLaunch({ url: '/pages/course/home' })
}

function openCart() {
  uni.navigateTo({ url: '/pages/cart/index' })
}

async function loadCartCount() {
  if (!uni.getStorageSync(ACCESS_TOKEN_KEY)) {
    cartCount.value = 0
    return
  }
  try {
    const cart = await getCartItems()
    cartCount.value = cart.total
  } catch {
    cartCount.value = 0
  }
}

function handlePrimaryTabScroll(event: any) {
  primaryTabScrollLeft.value = Number(event.detail?.scrollLeft || 0)
}

async function syncPrimaryTabAffordance() {
  await nextTick()
  measurePrimaryTabAffordance()
}

function measurePrimaryTabAffordance() {
  uni.createSelectorQuery()
    .select('.primary-tab-shell')
    .boundingClientRect()
    .select('.primary-tab-row')
    .boundingClientRect()
    .exec((result) => {
      const shellRect = result?.[0]
      const rowRect = result?.[1]
      const viewportWidth = Number(shellRect?.width || 0)
      const contentWidth = Number(rowRect?.width || 0)
      const canScroll = contentWidth - viewportWidth > 16

      primaryTabViewportWidth.value = viewportWidth
      primaryTabContentWidth.value = contentWidth
      isPrimaryTabScrollable.value = canScroll

      if (!canScroll) {
        primaryTabScrollLeft.value = 0
        clearPrimaryTabHintTimers()
        return
      }

      primaryTabScrollLeft.value = Math.min(primaryTabScrollLeft.value, Math.max(contentWidth - viewportWidth, 0))
      playPrimaryTabHint()
    })
}

function playPrimaryTabHint() {
  if (hasPlayedPrimaryTabHint.value || !primaryTabScrollMax.value) {
    return
  }
  const hintDistance = Math.min(primaryTabScrollMax.value, 10)
  if (hintDistance < 4) {
    return
  }
  hasPlayedPrimaryTabHint.value = true
  clearPrimaryTabHintTimers()
  primaryTabHintStartTimer = setTimeout(() => {
    primaryTabScrollLeft.value = hintDistance
  }, 260)
  primaryTabHintReturnTimer = setTimeout(() => {
    primaryTabScrollLeft.value = 0
  }, 760)
  primaryTabHintCleanupTimer = setTimeout(() => {
    clearPrimaryTabHintTimers()
  }, 1180)
}

function clearPrimaryTabHintTimers() {
  if (primaryTabHintStartTimer) {
    clearTimeout(primaryTabHintStartTimer)
    primaryTabHintStartTimer = null
  }
  if (primaryTabHintReturnTimer) {
    clearTimeout(primaryTabHintReturnTimer)
    primaryTabHintReturnTimer = null
  }
  if (primaryTabHintCleanupTimer) {
    clearTimeout(primaryTabHintCleanupTimer)
    primaryTabHintCleanupTimer = null
  }
}

onHide(() => {
  clearPrimaryTabHintTimers()
})

onUnload(() => {
  clearPrimaryTabHintTimers()
})
</script>

<style scoped lang="scss">
.course-list-page {
  min-height: 100vh;
  padding-bottom: calc(136rpx + env(safe-area-inset-bottom));
  background: transparent;
}

.list-shell {
  width: 100%;
  max-width: 750rpx;
  margin: 0 auto;
  padding: 20rpx 24rpx 44rpx;
}

.list-intro {
  margin-top: 20rpx;
}

.list-intro__kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.list-intro__title {
  margin-top: 10rpx;
  color: var(--wy-ink);
  font-size: 44rpx;
  font-weight: 900;
  line-height: 1.1;
}

.list-intro__subtitle {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.65;
}

.primary-tab-scroll,
.secondary-tab-scroll {
  white-space: nowrap;
  -ms-overflow-style: none;
  scrollbar-width: none;
}

.primary-tab-shell {
  position: relative;
  margin-top: 24rpx;
  padding-bottom: 18rpx;
}

.primary-tab-scroll {
  position: relative;
  z-index: 1;
}

.primary-tab-row,
.secondary-tab-row {
  display: inline-flex;
}

.primary-tab-row {
  gap: 14rpx;
  padding: 4rpx 72rpx 10rpx 2rpx;
}

.primary-tab {
  display: inline-flex;
  min-height: 66rpx;
  align-items: center;
  justify-content: center;
  padding: 0 24rpx;
  border-radius: 999rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  background: rgba(255, 255, 255, 0.82);
  color: #6f5c52;
  font-size: 26rpx;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: var(--wy-shadow-soft);
}

.primary-tab.active {
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #ffffff;
  box-shadow: 0 14rpx 24rpx rgba(251, 84, 79, 0.18);
}

.primary-tab-shell__fade {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 22rpx;
  width: 108rpx;
  z-index: 2;
  pointer-events: none;
  background: linear-gradient(90deg, rgba(255, 247, 243, 0) 0%, rgba(255, 247, 243, 0.72) 42%, #fff7f3 100%);
  transition: opacity 0.2s ease;
}

.primary-tab-shell__fade--hidden {
  opacity: 0;
}

.primary-tab-indicator {
  position: absolute;
  left: 50%;
  bottom: 0;
  z-index: 2;
  width: 96rpx;
  height: 6rpx;
  transform: translateX(-50%);
  pointer-events: none;
}

.primary-tab-indicator__track {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  border-radius: 999rpx;
  background: rgba(186, 146, 128, 0.18);
}

.primary-tab-indicator__thumb {
  position: absolute;
  top: 0;
  bottom: 0;
  min-width: 24rpx;
  border-radius: 999rpx;
  background: linear-gradient(90deg, rgba(255, 163, 73, 0.92), rgba(251, 84, 79, 0.98));
  box-shadow: 0 0 12rpx rgba(251, 84, 79, 0.18);
  transition: width 0.18s ease, left 0.18s ease;
}

.secondary-tab-scroll {
  margin-top: 18rpx;
}

.secondary-tab-row {
  gap: 12rpx;
  padding-bottom: 4rpx;
}

.secondary-tab,
.result-bar__sort-trigger {
  display: flex;
  min-height: 56rpx;
  align-items: center;
  justify-content: center;
  padding: 0 24rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.82);
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  color: #9f8a7f;
  font-size: 22rpx;
  font-weight: 700;
  box-shadow: var(--wy-shadow-soft);
}

.secondary-tab.active {
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  border-color: rgba(251, 84, 79, 0.18);
}

.list-panel {
  position: relative;
  margin-top: 22rpx;
}

.result-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-bottom: 16rpx;
  padding: 0 6rpx;
}

.result-bar__label {
  color: var(--wy-ink);
  font-size: 24rpx;
  font-weight: 800;
}

.result-bar__sort {
  position: relative;
  z-index: 3;
}

.result-bar__sort-trigger {
  gap: 12rpx;
  padding: 0 22rpx 0 24rpx;
}

.result-bar__sort-trigger.active {
  background: rgba(255, 163, 73, 0.14);
  border-color: rgba(255, 163, 73, 0.24);
}

.result-bar__hint {
  color: #9f8a7f;
  font-size: 22rpx;
  font-weight: 700;
}

.result-bar__sort-arrow {
  width: 12rpx;
  height: 12rpx;
  margin-top: -6rpx;
  border-right: 2rpx solid #c5a18f;
  border-bottom: 2rpx solid #c5a18f;
  transform: rotate(45deg);
  transition: transform 0.2s ease, margin-top 0.2s ease;
}

.result-bar__sort-arrow.active {
  margin-top: 6rpx;
  transform: rotate(-135deg);
}

.result-bar__sort-menu {
  position: absolute;
  top: calc(100% + 14rpx);
  right: 0;
  display: flex;
  min-width: 220rpx;
  flex-direction: column;
  gap: 8rpx;
  padding: 12rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.98);
  box-shadow: 0 18rpx 36rpx rgba(119, 69, 41, 0.14);
}

.result-bar__sort-option {
  display: flex;
  min-height: 60rpx;
  align-items: center;
  padding: 0 18rpx;
  border-radius: 18rpx;
  color: #8f7769;
  font-size: 22rpx;
  font-weight: 700;
}

.result-bar__sort-option:active {
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
}

.sort-menu-mask {
  position: fixed;
  inset: 0;
  z-index: 2;
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.paging-note {
  padding: 26rpx 0 8rpx;
  color: var(--wy-faint);
  font-size: 24rpx;
  text-align: center;
}

.primary-tab-scroll :deep(::-webkit-scrollbar),
.secondary-tab-scroll :deep(::-webkit-scrollbar) {
  display: none;
  width: 0;
  height: 0;
  background: transparent;
}

.primary-tab-scroll :deep(.uni-scroll-view::-webkit-scrollbar),
.secondary-tab-scroll :deep(.uni-scroll-view::-webkit-scrollbar),
.primary-tab-scroll :deep(.uni-scroll-view-content::-webkit-scrollbar),
.secondary-tab-scroll :deep(.uni-scroll-view-content::-webkit-scrollbar) {
  display: none;
  width: 0;
  height: 0;
  background: transparent;
}
</style>
