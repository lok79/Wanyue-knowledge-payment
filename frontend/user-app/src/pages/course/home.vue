<template>
  <view class="course-home-page">
    <view class="home-shell">
      <PrimaryTopBar
        v-model="keyword"
        class="fade-up"
        :cart-count="cartCount"
        placeholder="搜索课程、老师、专场"
        @search="goListWithKeyword"
        @cart="openCart"
      />

      <StatePanel
        v-if="loading"
        tone="loading"
        title="首页内容加载中"
        description="正在整理分类、专题和推荐课程。"
      >
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel
        v-else-if="errorMsg"
        tone="error"
        title="首页加载失败"
        :description="errorMsg"
      >
        <template #actions>
          <button class="primary-btn" @tap="loadHome">重新加载</button>
        </template>
      </StatePanel>

      <view v-else class="home-content fade-up">
        <view v-if="continueCourse" class="learning-entry-card" @tap="continueStudyFromHome">
          <view class="learning-entry-card__head">
            <view>
              <view class="home-section-kicker">CONTINUE LEARNING</view>
              <view class="home-section-title">继续学习</view>
            </view>
            <button class="section-link" @tap.stop="openLearnCenter">学习中心</button>
          </view>
          <view class="learning-entry-card__body">
            <view class="learning-entry-card__main">
              <view class="learning-entry-card__course">{{ continueCourse.title }}</view>
              <view class="learning-entry-card__meta">{{ continueCourse.teacherName }} · {{ continueCourse.continueLessonTitle || '等待开始第一节课' }}</view>
              <view class="learning-entry-card__progress">
                <view class="learning-entry-card__progress-head">
                  <text>总进度</text>
                  <text>{{ formatProgressPercent(continueCourse.overallProgressPercentDecimal ?? continueCourse.overallProgressPercent) }}</text>
                </view>
                <view class="learning-entry-card__progress-track">
                  <view class="learning-entry-card__progress-fill" :style="{ width: `${continueCourseProgress}%` }" />
                </view>
              </view>
            </view>
            <view class="learning-entry-card__action">
              {{ continueCourse.continueLessonId ? '继续学习' : '打开课程' }}
            </view>
          </view>
        </view>

        <!-- <view class="hero-banner" @tap="goList()">
          <view class="hero-banner__badge">研习专场</view>
          <view class="hero-banner__title">
            把好课装进
            <text class="hero-banner__title-break">今天的学习计划</text>
          </view>
          <view class="hero-banner__subtitle">
            视频、图文、直播课程统一发现，热门专题和新课优惠一起看。
          </view>
          <view class="hero-banner__stats">
            <view class="hero-stat">
              <text class="hero-stat__value">{{ home?.categories.length || 0 }}</text>
              <text class="hero-stat__label">课程分类</text>
            </view>
            <view class="hero-stat">
              <text class="hero-stat__value">{{ featuredCourses.length }}</text>
              <text class="hero-stat__label">精选推荐</text>
            </view>
            <view class="hero-stat">
              <text class="hero-stat__value">{{ newestCourses.length }}</text>
              <text class="hero-stat__label">今日上新</text>
            </view>
          </view>
          <view class="hero-banner__ghost">01</view>
        </view> -->

        <view v-if="quickCategories.length" class="quick-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">QUICK ENTRY</view>
              <view class="home-section-title">热门方向</view>
            </view>
            <!-- <button class="section-link" @tap="goList()">查看全部</button> -->
          </view>
          <view class="quick-grid">
            <view
              v-for="item in quickCategories"
              :key="item.id"
              class="quick-item"
              @tap="goList(item.id)"
            >
              <view class="quick-icon" :style="{ background: item.color }">
                <text class="quick-glyph">{{ item.glyph }}</text>
              </view>
              <text class="quick-label">{{ item.name }}</text>
            </view>
          </view>
        </view>

        <StatePanel
          v-else
          tone="empty"
          title="分类暂未准备好"
          description="当前没有可展示的课程分类。"
        />

        <view class="news-strip" @tap="openNews">
          <view class="news-strip__tag">今日动态</view>
          <text class="news-strip__text">{{ newsText }}</text>
          <text class="news-strip__arrow">›</text>
        </view>

        <view v-if="teacherDiscoveryLoading || recommendedTeachers.length" class="teacher-recommend-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">TEACHER PICKS</view>
              <view class="home-section-title">讲师推荐</view>
            </view>
          </view>

          <StatePanel
            v-if="teacherDiscoveryLoading"
            tone="loading"
            title="讲师推荐加载中"
            description="课程合集、直播安排和讲师推荐正在同步。"
          />
          <scroll-view v-else class="teacher-recommend-scroll" scroll-x enable-flex show-scrollbar="false">
            <view class="teacher-recommend-row">
              <view
                v-for="teacher in recommendedTeachers"
                :key="teacher.teacherId"
                class="teacher-recommend-card"
                @tap="openTeacherHome(teacher.teacherId)"
              >
                <view class="teacher-recommend-card__top">
                  <image
                    v-if="teacher.avatarUrl"
                    class="teacher-recommend-card__avatar"
                    :src="resolveAvatarImage(teacher.avatarUrl)"
                    mode="aspectFill"
                  />
                  <view v-else class="teacher-recommend-card__avatar teacher-recommend-card__avatar--placeholder">
                    {{ teacher.displayName.slice(0, 1) }}
                  </view>
                  <text class="teacher-recommend-card__follow">{{ teacher.following ? '已关注' : '推荐' }}</text>
                </view>
                <view class="teacher-recommend-card__name">{{ teacher.displayName }}</view>
                <view class="teacher-recommend-card__headline">{{ teacher.headline }}</view>
                <view class="teacher-recommend-card__meta">
                  {{ teacher.courseCount }} 门课 · {{ teacher.livingLiveCount + teacher.upcomingLiveCount }} 场直播
                </view>
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="promo-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">NEWCOMER BENEFIT</view>
              <view class="home-section-title">礼遇与活动</view>
            </view>
          </view>

          <view class="promo-carousel">
            <swiper
              class="promo-swiper"
              circular
              autoplay
              :interval="3600"
              :duration="520"
              @change="handlePromoChange"
            >
              <swiper-item v-for="item in promoSlides" :key="item.id">
                <view class="promo-slide" @tap="openPromo(item)">
                  <image class="promo-slide__cover" :src="resolveBannerImage(item.coverUrl)" mode="aspectFill" />
                  <view class="promo-slide__overlay" :class="`promo-slide__overlay--${item.theme}`" />
                  <view class="promo-slide__content">
                    <text v-if="item.eyebrow" class="promo-slide__eyebrow">{{ item.eyebrow }}</text>
                    <text class="promo-slide__title">{{ item.title }}</text>
                    <text v-if="item.subtitle" class="promo-slide__subtitle">{{ item.subtitle }}</text>
                    <text v-if="item.chip" class="promo-slide__chip">{{ item.chip }}</text>
                  </view>
                  <text v-if="item.corner" class="promo-slide__corner">{{ item.corner }}</text>
                </view>
              </swiper-item>
            </swiper>

            <view class="promo-dots">
              <view
                v-for="(item, index) in promoSlides"
                :key="item.id"
                class="promo-dot"
                :class="{ 'promo-dot--active': index === currentPromoIndex }"
              />
            </view>
          </view>
        </view>

        <view v-if="specialTopics.length" class="topic-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">SPECIAL TOPICS</view>
              <view class="home-section-title">课程专场</view>
            </view>
          </view>

          <scroll-view class="topic-strip" scroll-x enable-flex show-scrollbar="false">
            <view class="topic-strip__row">
              <view
                v-for="item in specialTopics"
                :key="item.id"
                class="topic-card"
                :style="{ background: item.surface }"
                @tap="goList(item.id)"
              >
                <text class="topic-card__badge">{{ item.badge }}</text>
                <text class="topic-card__title">{{ item.name }}</text>
                <text class="topic-card__desc">{{ item.description }}</text>
                <text class="topic-card__course">{{ item.courseTitle }}</text>
                <text class="topic-card__glyph">{{ item.glyph }}</text>
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="featured-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">HOT PICKS</view>
              <view class="home-section-title">热门精选</view>
            </view>
            <button class="section-link" @tap="goList()">更多好课</button>
          </view>

          <view v-if="leadCourse" class="featured-lead" @tap="goDetail(leadCourse.id)">
            <image class="featured-lead__cover" :src="resolveBannerImage(leadCourse.coverUrl)" mode="aspectFill" />
            <view class="featured-lead__overlay" />
            <view class="featured-lead__content">
              <view class="featured-lead__badges">
                <text class="featured-lead__badge featured-lead__badge--hot">热门课程</text>
                <text class="featured-lead__badge">{{ leadCourse.categoryName || leadCourse.contentForm }}</text>
              </view>
              <text class="featured-lead__title">{{ leadCourse.title }}</text>
              <text class="featured-lead__meta">{{ leadCourse.teacherName }} · {{ leadCourse.lessonCount }} 节课</text>
              <view class="featured-lead__foot">
                <text class="featured-lead__price">{{ formatPrice(leadCourse.priceCent, leadCourse.payType, leadCourse.owned) }}</text>
                <text class="featured-lead__score">{{ leadCourse.avgRating > 0 ? `${leadCourse.avgRating.toFixed(1)} 分` : '正在热卖' }}</text>
              </view>
            </view>
          </view>

          <view v-if="featuredSupportCourses.length" class="featured-support">
            <view
              v-for="item in featuredSupportCourses"
              :key="item.id"
              class="featured-support__item"
              @tap="goDetail(item.id)"
            >
              <image class="featured-support__cover" :src="resolveBannerImage(item.coverUrl)" mode="aspectFill" />
              <view class="featured-support__main">
                <text class="featured-support__title">{{ item.title }}</text>
                <text class="featured-support__meta">{{ item.teacherName }} · {{ item.buyCount }} 人学习</text>
              </view>
              <text class="featured-support__price">{{ formatPrice(item.priceCent, item.payType, item.owned) }}</text>
            </view>
          </view>
        </view>

        <view class="newest-section">
          <view class="home-section-head">
            <view>
              <view class="home-section-kicker">LATEST COURSES</view>
              <view class="home-section-title">新课上架</view>
            </view>
          </view>

          <view v-if="newestCourses.length" class="newest-list">
            <view
              v-for="item in newestCourses"
              :key="item.id"
              class="newest-card"
              @tap="goDetail(item.id)"
            >
              <image class="newest-card__cover" :src="resolveBannerImage(item.coverUrl)" mode="aspectFill" />
              <view class="newest-card__body">
                <view class="newest-card__badges">
                  <text class="newest-card__badge">{{ item.categoryName || item.contentForm }}</text>
                  <text class="newest-card__badge newest-card__badge--soft">{{ item.lessonCount }} 节</text>
                </view>
                <text class="newest-card__title">{{ item.title }}</text>
                <text class="newest-card__meta">{{ item.teacherName }}</text>
                <view class="newest-card__foot">
                  <text class="newest-card__price">{{ formatPrice(item.priceCent, item.payType, item.owned) }}</text>
                  <text class="newest-card__count">{{ item.buyCount }} 人学习</text>
                </view>
              </view>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="新课正在准备中"
            description="教师完成建课并通过审核后，这里会出现最新课程。"
          />
        </view>
      </view>
    </view>

    <BottomNavBar active="home" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { getCourseHome } from '@/api/course'
import { getMyCourses } from '@/api/learn'
import { getCartItems } from '@/api/order'
import { getTeacherDiscovery } from '@/api/teacher'
import { ApiError } from '@/api/http'
import BottomNavBar from '@/components/navigation/BottomNavBar.vue'
import PrimaryTopBar from '@/components/navigation/PrimaryTopBar.vue'
import StatePanel from '@/components/ui/StatePanel.vue'
import { ACCESS_TOKEN_KEY } from '@/constants/storage'
import { useAuthStore } from '@/stores/auth'
import type {
  CourseCard,
  CourseHomeBanner,
  CourseHomeResponse,
  MyCourseItem,
  TeacherCardSummary,
  TeacherDiscoveryResponse,
} from '@/types/api'
import { resolveImageUrl } from '@/utils/media'
import { buildOnboardingUrl, needsProfileOnboarding } from '@/utils/onboarding'
import { formatCoursePrice } from '@/utils/trade'

type QuickCategory = {
  id: number
  name: string
  color: string
  glyph: string
}

type PromoSlide = {
  id: string
  coverUrl: string
  theme: 'gold' | 'rose' | 'blue'
  eyebrow: string
  title: string
  subtitle: string
  chip: string
  corner: string
  linkType: 'NONE' | 'COURSE_LIST' | 'LIVE_SQUARE' | 'NEWS_LIST' | 'CUSTOM_PATH'
  linkValue?: string
}

type TopicCard = QuickCategory & {
  badge: string
  description: string
  courseTitle: string
  surface: string
}

const loading = ref(true)
const errorMsg = ref('')
const authStore = useAuthStore()
const home = ref<CourseHomeResponse | null>(null)
const keyword = ref('')
const cartCount = ref(0)
const currentPromoIndex = ref(0)
const continueCourse = ref<MyCourseItem | null>(null)
const sessionActive = ref(false)
const teacherDiscoveryLoading = ref(false)
const teacherDiscovery = ref<TeacherDiscoveryResponse | null>(null)

const defaultPromoSlides: PromoSlide[] = [
  {
    id: 'newcomer',
    coverUrl: '/static/home/promo-banner-3.svg',
    theme: 'gold',
    eyebrow: '新人礼遇',
    title: '爆款上新',
    subtitle: '新客专享券到账，热门课程限时领',
    chip: '今日推荐',
    corner: 'NEW',
    linkType: 'COURSE_LIST',
  },
  {
    id: 'preorder',
    coverUrl: '/static/home/promo-banner-1.svg',
    theme: 'rose',
    eyebrow: '专场折扣',
    title: '限时活动',
    subtitle: '预约享专属优惠，课程开售即时提醒',
    chip: '马上查看',
    corner: 'SALE',
    linkType: 'COURSE_LIST',
  },
  {
    id: 'live',
    coverUrl: '/static/home/promo-banner-2.svg',
    theme: 'blue',
    eyebrow: '直播抢位',
    title: '名师直播',
    subtitle: '今晚 8 点开讲，提前预约领讲义',
    chip: '立即预约',
    corner: 'LIVE',
    linkType: 'LIVE_SQUARE',
  },
]

const categoryDecorations = [
  { glyph: '考', color: 'linear-gradient(135deg, #ff8b66, #fb544f)' },
  { glyph: '职', color: 'linear-gradient(135deg, #ffb35f, #ff8d3d)' },
  { glyph: '技', color: 'linear-gradient(135deg, #7d8eff, #5e68ff)' },
  { glyph: '商', color: 'linear-gradient(135deg, #ff87ab, #ff667f)' },
  { glyph: '语', color: 'linear-gradient(135deg, #8f86ff, #745cff)' },
  { glyph: '金', color: 'linear-gradient(135deg, #ffbf69, #ff954f)' },
  { glyph: '互', color: 'linear-gradient(135deg, #69d7bb, #3fbe9d)' },
  { glyph: '管', color: 'linear-gradient(135deg, #64b9ff, #4d8eff)' },
  { glyph: '家', color: 'linear-gradient(135deg, #ffc87a, #ffac52)' },
  { glyph: '练', color: 'linear-gradient(135deg, #ff9c7c, #ff725d)' },
]

const topicRecipes = [
  {
    badge: '考前冲刺',
    description: '围绕高频需求，更快找到适合自己的课。',
    surface: 'linear-gradient(135deg, rgba(255, 108, 94, 0.16), rgba(255, 176, 110, 0.22))',
  },
  {
    badge: '职场进阶',
    description: '把实战软件、表达训练和求职能力组合到一起。',
    surface: 'linear-gradient(135deg, rgba(255, 187, 110, 0.18), rgba(255, 231, 165, 0.26))',
  },
  {
    badge: '精选专题',
    description: '适合用来做首页转化位，兼顾品牌感和内容感。',
    surface: 'linear-gradient(135deg, rgba(121, 136, 255, 0.16), rgba(162, 117, 255, 0.22))',
  },
  {
    badge: '高频上新',
    description: '把持续更新的新课单独陈列，强化平台活力。',
    surface: 'linear-gradient(135deg, rgba(255, 152, 102, 0.15), rgba(251, 84, 79, 0.2))',
  },
]

const quickCategories = computed<QuickCategory[]>(() => {
  return (home.value?.categories || []).slice(0, 10).map((item, index) => ({
    id: item.id,
    name: item.name,
    glyph: categoryDecorations[index % categoryDecorations.length].glyph,
    color: categoryDecorations[index % categoryDecorations.length].color,
  }))
})

const featuredCourses = computed<CourseCard[]>(() => {
  const hot = home.value?.hotCourses || []
  const newest = home.value?.newestCourses || []
  const map = new Map<number, CourseCard>()
  hot.concat(newest).forEach((item) => {
    if (!map.has(item.id)) {
      map.set(item.id, item)
    }
  })
  return Array.from(map.values()).slice(0, 4)
})

const newestCourses = computed<CourseCard[]>(() => {
  return (home.value?.newestCourses || []).slice(0, 4)
})

const leadCourse = computed(() => featuredCourses.value[0] || null)
const featuredSupportCourses = computed(() => featuredCourses.value.slice(1, 4))

const specialTopics = computed<TopicCard[]>(() => {
  const sourceCourses = featuredCourses.value.concat(newestCourses.value)
  return quickCategories.value.slice(0, 4).map((item, index) => ({
    ...item,
    ...topicRecipes[index % topicRecipes.length],
    courseTitle: sourceCourses[index]?.title || '精选课程持续上新',
  }))
})

const newsText = computed(() => {
  const first = leadCourse.value
  if (first) {
    return `${first.teacherName} 的《${first.title}》正在热卖，点进来看看今天的专场安排。`
  }
  return '课程专区正在更新，热门内容稍后上架。'
})

const promoSlides = computed<PromoSlide[]>(() => {
  const configured = (home.value?.promoBanners || [])
    .filter((item) => item.enabled && item.imageUrl)
    .sort((left, right) => left.sort - right.sort)
    .map((item) => toPromoSlide(item))
  return configured.length ? configured : defaultPromoSlides
})
const continueCourseProgress = computed(() => {
  if (!continueCourse.value) {
    return 0
  }
  return Math.max(0, Math.min(100, continueCourse.value.overallProgressPercentDecimal ?? continueCourse.value.overallProgressPercent))
})
const recommendedTeachers = computed<TeacherCardSummary[]>(() => teacherDiscovery.value?.recommendedTeachers || [])

onShow(() => {
  void handlePageShow()
})

async function handlePageShow() {
  syncSessionState()
  const allowed = await ensureOnboardingReady('/pages/course/home')
  if (!allowed) {
    return
  }
  if (!home.value && !loading.value) {
    loadHome()
  }
  loadCartCount()
  loadContinueCourse()
  loadTeacherDiscovery()
}

onPullDownRefresh(async () => {
  syncSessionState()
  const allowed = await ensureOnboardingReady('/pages/course/home')
  if (!allowed) {
    uni.stopPullDownRefresh()
    return
  }
  await Promise.allSettled([loadHome(), loadCartCount(), loadContinueCourse(), loadTeacherDiscovery()])
  uni.stopPullDownRefresh()
})

loadHome()

async function loadHome() {
  loading.value = true
  errorMsg.value = ''
  try {
    home.value = await getCourseHome()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '首页加载失败'
  } finally {
    loading.value = false
  }
}

async function loadContinueCourse() {
  if (!sessionActive.value) {
    continueCourse.value = null
    return
  }
  try {
    const response = await getMyCourses()
    continueCourse.value = [...response.list].sort((left, right) => {
      const leftTime = left.lastLearnAt ? new Date(left.lastLearnAt).getTime() : 0
      const rightTime = right.lastLearnAt ? new Date(right.lastLearnAt).getTime() : 0
      if (leftTime !== rightTime) {
        return rightTime - leftTime
      }
      return (right.overallProgressPercentDecimal ?? right.overallProgressPercent) - (left.overallProgressPercentDecimal ?? left.overallProgressPercent)
    })[0] || null
  } catch {
    continueCourse.value = null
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

async function ensureOnboardingReady(redirectUrl: string) {
  if (!sessionActive.value) {
    return true
  }
  if (needsProfileOnboarding(authStore.profile)) {
    uni.reLaunch({ url: buildOnboardingUrl(redirectUrl) })
    return false
  }
  if (authStore.profile) {
    return true
  }
  try {
    const profile = await authStore.refreshProfile()
    if (needsProfileOnboarding(profile)) {
      uni.reLaunch({ url: buildOnboardingUrl(redirectUrl) })
      return false
    }
  } catch {
    // keep page available if profile refresh fails
  }
  return true
}

function goList(categoryId?: number) {
  const query = []
  if (categoryId) {
    query.push(`categoryId=${categoryId}`)
  }
  if (keyword.value) {
    query.push(`keyword=${encodeURIComponent(keyword.value)}`)
  }
  uni.navigateTo({ url: `/pages/course/list${query.length ? `?${query.join('&')}` : ''}` })
}

function goListWithKeyword() {
  goList()
}

function goDetail(courseId: number) {
  uni.navigateTo({ url: `/pages/course/detail?id=${courseId}` })
}

function openCart() {
  uni.navigateTo({ url: '/pages/cart/index' })
}

function openNews() {
  uni.navigateTo({ url: '/pages/news/list' })
}

function continueStudyFromHome() {
  if (!continueCourse.value) {
    return
  }
  if (continueCourse.value.continueLessonId) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${continueCourse.value.courseId}&lessonId=${continueCourse.value.continueLessonId}` })
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${continueCourse.value.courseId}` })
}

function openLearnCenter() {
  uni.reLaunch({ url: '/pages/learn/index' })
}

function openTeacherHome(teacherId: number) {
  uni.navigateTo({ url: `/pages/teacher/detail?id=${teacherId}` })
}

function formatPrice(priceCent: number, payType: 'FREE' | 'PAID', owned: boolean) {
  return formatCoursePrice(priceCent, payType, owned)
}

function handlePromoChange(event: { detail?: { current?: number } }) {
  currentPromoIndex.value = event.detail?.current || 0
}

function openPromo(item: PromoSlide) {
  switch (item.linkType) {
    case 'LIVE_SQUARE':
      uni.navigateTo({ url: '/pages/live/square' })
      return
    case 'NEWS_LIST':
      openNews()
      return
    case 'CUSTOM_PATH':
      if (item.linkValue) {
        uni.navigateTo({ url: item.linkValue })
      }
      return
    case 'NONE':
      return
    default:
      goList()
  }
}

function resolveBannerImage(src: string) {
  return resolveImageUrl(src, 'image')
}

function resolveAvatarImage(src: string) {
  return resolveImageUrl(src, 'avatar')
}

function formatProgressPercent(value: number) {
  const safeValue = Math.max(0, Math.min(100, Number.isFinite(value) ? value : 0))
  const truncated = Math.floor(safeValue * 10) / 10
  return Number.isInteger(truncated) ? `${truncated}%` : `${truncated.toFixed(1)}%`
}

async function loadCartCount() {
  if (!sessionActive.value) {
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

function toPromoSlide(item: CourseHomeBanner): PromoSlide {
  return {
    id: item.id,
    coverUrl: item.imageUrl,
    theme: item.theme || 'gold',
    eyebrow: item.eyebrow || '',
    title: item.title,
    subtitle: item.subtitle || '',
    chip: item.chip || '',
    corner: item.corner || '',
    linkType: item.linkType || 'NONE',
    linkValue: item.linkValue || '',
  }
}

function syncSessionState() {
  sessionActive.value = Boolean(uni.getStorageSync(ACCESS_TOKEN_KEY))
}
</script>

<style scoped lang="scss">
.course-home-page {
  min-height: 100vh;
  padding-bottom: calc(136rpx + env(safe-area-inset-bottom));
  background: transparent;
}

.home-shell {
  width: 100%;
  max-width: 750rpx;
  margin: 0 auto;
  padding: 20rpx 24rpx 44rpx;
}

.home-content {
  margin-top: 18rpx;
}

.hero-banner {
  position: relative;
  overflow: hidden;
  padding: 30rpx 30rpx 28rpx;
  border-radius: 38rpx;
  background:
    radial-gradient(circle at 10% 18%, rgba(255, 204, 144, 0.34), transparent 16%),
    radial-gradient(circle at 88% 12%, rgba(255, 170, 126, 0.22), transparent 18%),
    linear-gradient(135deg, #ff7f61 0%, var(--wy-accent) 46%, #f14a4b 100%);
  box-shadow: 0 28rpx 72rpx rgba(251, 84, 79, 0.22);
}

.hero-banner__badge {
  display: inline-flex;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  color: #fff5ee;
  font-size: 20rpx;
  font-weight: 800;
  letter-spacing: 1rpx;
}

.hero-banner__title {
  position: relative;
  z-index: 2;
  margin-top: 18rpx;
  color: #fffdfa;
  font-size: 56rpx;
  font-weight: 900;
  line-height: 1.04;
  letter-spacing: -1rpx;
}

.hero-banner__title-break {
  display: block;
  margin-top: 8rpx;
}

.hero-banner__subtitle {
  position: relative;
  z-index: 2;
  max-width: 470rpx;
  margin-top: 18rpx;
  color: rgba(255, 248, 241, 0.9);
  font-size: 24rpx;
  line-height: 1.68;
}

.hero-banner__stats {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
  margin-top: 26rpx;
}

.hero-stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.14);
  backdrop-filter: blur(12rpx);
}

.hero-stat__value {
  display: block;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 900;
}

.hero-stat__label {
  display: block;
  margin-top: 8rpx;
  color: rgba(255, 246, 239, 0.88);
  font-size: 20rpx;
}

.hero-banner__ghost {
  position: absolute;
  right: 28rpx;
  bottom: -8rpx;
  color: rgba(255, 233, 220, 0.18);
  font-size: 146rpx;
  font-weight: 900;
  line-height: 1;
}

.quick-section,
.teacher-recommend-section,
.topic-section,
.promo-section,
.featured-section,
.newest-section {
  margin-top: 32rpx;
}

.learning-entry-card {
  margin-top: 8rpx;
  padding: 28rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  border-radius: 34rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 188, 144, 0.22), transparent 24%),
    linear-gradient(135deg, rgba(255, 255, 255, 0.98), rgba(255, 247, 242, 0.98));
  box-shadow: 0 24rpx 54rpx rgba(183, 96, 61, 0.08);
}

.learning-entry-card__head,
.learning-entry-card__progress-head,
.learning-entry-card__body {
  display: flex;
}

.learning-entry-card__head {
  align-items: start;
  justify-content: space-between;
  gap: 18rpx;
}

.learning-entry-card__body {
  align-items: end;
  gap: 18rpx;
  margin-top: 22rpx;
}

.learning-entry-card__main {
  min-width: 0;
  flex: 1;
}

.learning-entry-card__course {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
  line-height: 1.28;
}

.learning-entry-card__meta {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.6;
}

.learning-entry-card__progress {
  margin-top: 18rpx;
}

.learning-entry-card__progress-head {
  justify-content: space-between;
  gap: 16rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.learning-entry-card__progress-track {
  height: 14rpx;
  margin-top: 12rpx;
  overflow: hidden;
  border-radius: 999rpx;
  background: rgba(119, 69, 41, 0.1);
}

.learning-entry-card__progress-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #ff8c61, var(--wy-accent));
}

.learning-entry-card__action {
  flex-shrink: 0;
  padding: 14rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
}

.today-plan-card {
  margin-top: 28rpx;
  padding: 28rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  border-radius: 34rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 209, 156, 0.18), transparent 22%),
    linear-gradient(135deg, rgba(255, 255, 255, 0.98), rgba(255, 248, 243, 0.98));
  box-shadow: 0 24rpx 54rpx rgba(183, 96, 61, 0.08);
}

.today-plan-card__body {
  margin-top: 4rpx;
}

.today-plan-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
}

.today-plan-stat {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.today-plan-stat__value {
  display: block;
  color: var(--wy-accent);
  font-size: 34rpx;
  font-weight: 900;
}

.today-plan-stat__label {
  display: block;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 20rpx;
}

.today-plan-progress {
  margin-top: 20rpx;
  padding: 20rpx 22rpx;
  border-radius: 26rpx;
  background: #fffdfa;
  border: 1rpx solid rgba(251, 84, 79, 0.1);
}

.today-plan-progress__head,
.today-plan-progress__foot,
.today-plan-item,
.teacher-recommend-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.today-plan-progress__head,
.today-plan-progress__foot {
  color: var(--wy-muted);
  font-size: 22rpx;
}

.today-plan-progress__track {
  height: 14rpx;
  margin-top: 12rpx;
  overflow: hidden;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
}

.today-plan-progress__fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #ff8e5c, var(--wy-accent));
}

.today-plan-progress__foot {
  margin-top: 12rpx;
}

.today-plan-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 18rpx;
}

.today-plan-item {
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: rgba(255, 247, 243, 0.92);
}

.today-plan-item__main {
  min-width: 0;
  flex: 1;
}

.today-plan-item__title {
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 800;
}

.today-plan-item__meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.today-plan-item__action {
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
  white-space: nowrap;
}

.home-section-head {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 18rpx;
  margin-bottom: 18rpx;
}

.home-section-kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.home-section-title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 38rpx;
  font-weight: 900;
  line-height: 1.08;
}

.section-link {
  min-width: 132rpx;
  min-height: 60rpx;
  padding: 0 20rpx;
  background: rgba(255, 255, 255, 0.78);
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 60rpx;
  box-shadow: var(--wy-shadow-soft);
}

.teacher-recommend-scroll {
  width: 100%;
}

.teacher-recommend-row {
  display: inline-flex;
  gap: 16rpx;
  min-width: 100%;
}

.teacher-recommend-card {
  width: 260rpx;
  padding: 22rpx;
  border-radius: 30rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 203, 152, 0.18), transparent 20%),
    rgba(255, 255, 255, 0.92);
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  box-shadow: var(--wy-shadow-soft);
}

.teacher-recommend-card__avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  background: #fff0e7;
}

.teacher-recommend-card__avatar--placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 28rpx;
  font-weight: 900;
}

.teacher-recommend-card__follow {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 20rpx;
  font-weight: 800;
}

.teacher-recommend-card__name {
  margin-top: 18rpx;
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 900;
}

.teacher-recommend-card__headline {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.55;
  min-height: 68rpx;
}

.teacher-recommend-card__meta {
  margin-top: 14rpx;
  color: #8f776b;
  font-size: 21rpx;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 26rpx 12rpx;
  padding: 8rpx 4rpx 0;
}

.quick-item {
  display: flex;
  min-width: 0;
  flex-direction: column;
  align-items: center;
}

.quick-icon {
  display: flex;
  width: 96rpx;
  height: 96rpx;
  align-items: center;
  justify-content: center;
  border-radius: 32rpx;
  box-shadow: 0 18rpx 32rpx rgba(183, 96, 61, 0.14);
}

.quick-glyph {
  color: #fff;
  font-size: 32rpx;
  font-weight: 900;
}

.quick-label {
  margin-top: 14rpx;
  color: #49352d;
  font-size: 24rpx;
  line-height: 1.34;
  text-align: center;
}

.news-strip {
  display: flex;
  align-items: center;
  gap: 14rpx;
  margin-top: 28rpx;
  padding: 22rpx 24rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: var(--wy-shadow-soft);
}

.news-strip__tag {
  flex: none;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 20rpx;
  font-weight: 800;
}

.news-strip__text {
  flex: 1;
  min-width: 0;
  color: var(--wy-muted);
  font-size: 23rpx;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.news-strip__arrow {
  color: #cfb7aa;
  font-size: 32rpx;
}

.topic-strip {
  width: 100%;
}

.topic-strip__row {
  display: flex;
  gap: 16rpx;
  width: max-content;
  padding-right: 6rpx;
}

.topic-card {
  position: relative;
  overflow: hidden;
  width: 310rpx;
  min-height: 214rpx;
  padding: 24rpx;
  border: 1rpx solid rgba(255, 255, 255, 0.5);
  border-radius: 30rpx;
  box-shadow: var(--wy-shadow-soft);
}

.topic-card__badge {
  display: inline-flex;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.6);
  color: #915737;
  font-size: 18rpx;
  font-weight: 800;
}

.topic-card__title {
  display: block;
  margin-top: 18rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.topic-card__desc {
  display: block;
  margin-top: 10rpx;
  color: #6f5f56;
  font-size: 22rpx;
  line-height: 1.6;
}

.topic-card__course {
  display: block;
  margin-top: 18rpx;
  max-width: 210rpx;
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.5;
}

.topic-card__glyph {
  position: absolute;
  right: 20rpx;
  bottom: 6rpx;
  color: rgba(255, 255, 255, 0.58);
  font-size: 88rpx;
  font-weight: 900;
  line-height: 1;
}

.promo-carousel {
  position: relative;
}

.promo-swiper {
  height: 230rpx;
}

.promo-slide {
  position: relative;
  overflow: hidden;
  min-height: 230rpx;
  border-radius: 34rpx;
  box-shadow: var(--wy-shadow);
}

.promo-slide__cover,
.promo-slide__overlay {
  position: absolute;
  inset: 0;
}

.promo-slide__cover {
  width: 100%;
  height: 100%;
}

.promo-slide__overlay--gold {
  background:
    linear-gradient(90deg, rgba(87, 34, 10, 0.14), rgba(87, 34, 10, 0)),
    linear-gradient(180deg, rgba(255, 255, 255, 0.05), rgba(255, 255, 255, 0));
}

.promo-slide__overlay--rose {
  background:
    linear-gradient(90deg, rgba(95, 18, 36, 0.18), rgba(95, 18, 36, 0)),
    linear-gradient(180deg, rgba(255, 255, 255, 0.05), rgba(255, 255, 255, 0));
}

.promo-slide__overlay--blue {
  background:
    linear-gradient(90deg, rgba(15, 43, 92, 0.18), rgba(15, 43, 92, 0)),
    linear-gradient(180deg, rgba(255, 255, 255, 0.05), rgba(255, 255, 255, 0));
}

.promo-slide__content {
  position: absolute;
  z-index: 2;
  inset: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 28rpx 160rpx 28rpx 34rpx;
}

.promo-slide__eyebrow,
.promo-slide__chip {
  display: inline-flex;
  width: fit-content;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  color: rgba(255, 251, 245, 0.96);
  font-size: 20rpx;
  font-weight: 800;
}

.promo-slide__title {
  margin-top: 14rpx;
  color: #fffdf9;
  font-size: 46rpx;
  font-weight: 900;
  line-height: 1.04;
}

.promo-slide__subtitle {
  margin-top: 10rpx;
  color: rgba(255, 247, 239, 0.9);
  font-size: 23rpx;
  line-height: 1.58;
}

.promo-slide__chip {
  margin-top: 16rpx;
}

.promo-slide__corner {
  position: absolute;
  right: 28rpx;
  top: 24rpx;
  z-index: 2;
  color: rgba(255, 247, 239, 0.78);
  font-size: 36rpx;
  font-weight: 900;
  letter-spacing: 1rpx;
}

.promo-dots {
  position: absolute;
  right: 28rpx;
  bottom: 18rpx;
  z-index: 3;
  display: flex;
  gap: 10rpx;
}

.promo-dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.42);
}

.promo-dot--active {
  width: 34rpx;
  border-radius: 999rpx;
  background: #fff;
}

.featured-lead {
  position: relative;
  overflow: hidden;
  min-height: 320rpx;
  border-radius: 34rpx;
  box-shadow: var(--wy-shadow);
}

.featured-lead__cover,
.featured-lead__overlay {
  position: absolute;
  inset: 0;
}

.featured-lead__cover {
  width: 100%;
  height: 100%;
}

.featured-lead__overlay {
  background: linear-gradient(180deg, rgba(22, 18, 16, 0.04), rgba(22, 18, 16, 0.68));
}

.featured-lead__content {
  position: absolute;
  inset: auto 0 0;
  z-index: 2;
  padding: 22rpx 24rpx 24rpx;
}

.featured-lead__badges {
  display: flex;
  gap: 10rpx;
  flex-wrap: wrap;
}

.featured-lead__badge {
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  color: #fff8f2;
  font-size: 20rpx;
  font-weight: 800;
}

.featured-lead__badge--hot {
  background: rgba(255, 163, 73, 0.92);
  color: #ffffff;
}

.featured-lead__title {
  display: block;
  margin-top: 14rpx;
  color: #ffffff;
  font-size: 34rpx;
  font-weight: 900;
  line-height: 1.36;
}

.featured-lead__meta {
  display: block;
  margin-top: 10rpx;
  color: rgba(255, 247, 239, 0.84);
  font-size: 23rpx;
}

.featured-lead__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 18rpx;
}

.featured-lead__price {
  color: #fff2c2;
  font-size: 32rpx;
  font-weight: 900;
}

.featured-lead__score {
  color: #fff6ef;
  font-size: 22rpx;
  font-weight: 700;
}

.featured-support {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 16rpx;
}

.featured-support__item {
  display: grid;
  grid-template-columns: 132rpx minmax(0, 1fr) auto;
  gap: 16rpx;
  align-items: center;
  padding: 16rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.88);
  box-shadow: var(--wy-shadow-soft);
}

.featured-support__cover {
  width: 132rpx;
  height: 100rpx;
  border-radius: 20rpx;
  background: #fff0e7;
}

.featured-support__main {
  min-width: 0;
}

.featured-support__title {
  display: block;
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 800;
  line-height: 1.4;
}

.featured-support__meta {
  display: block;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.featured-support__price {
  color: var(--wy-accent);
  font-size: 26rpx;
  font-weight: 900;
}

.newest-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
}

.newest-card {
  overflow: hidden;
  border: 1rpx solid var(--wy-line);
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--wy-shadow-soft);
}

.newest-card__cover {
  width: 100%;
  height: 220rpx;
  background: #fff0e7;
}

.newest-card__body {
  padding: 20rpx;
}

.newest-card__badges {
  display: flex;
  gap: 8rpx;
  flex-wrap: wrap;
}

.newest-card__badge {
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-accent);
  font-size: 18rpx;
  font-weight: 800;
}

.newest-card__badge--soft {
  background: #fff2ea;
  color: #a88775;
}

.newest-card__title {
  display: block;
  min-height: 74rpx;
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
  line-height: 1.36;
}

.newest-card__meta {
  display: block;
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.newest-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-top: 16rpx;
}

.newest-card__price {
  color: var(--wy-accent);
  font-size: 28rpx;
  font-weight: 900;
}

.newest-card__count {
  color: var(--wy-muted);
  font-size: 20rpx;
}
</style>
