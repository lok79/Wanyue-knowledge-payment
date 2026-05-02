<template>
  <view class="course-detail-page">
    <view class="page-shell">
      <StatePanel v-if="loading" tone="loading" title="正在打开课程详情" description="顶部信息和课时目录正在同步。">
        <template #actions>
          <button class="secondary-btn" disabled>加载中</button>
        </template>
      </StatePanel>

      <StatePanel v-else-if="errorMsg" tone="error" title="课程详情加载失败" :description="errorMsg">
        <template #actions>
          <button class="primary-btn" @tap="loadDetail">重新加载</button>
          <button class="secondary-btn" @tap="goList">返回列表</button>
        </template>
      </StatePanel>

      <view v-else-if="detail" class="fade-up">
        <view class="detail-hero">
          <WyImage
            class="detail-cover"
            :src="detail.coverUrl"
            mode="aspectFill"
            loading-text="封面加载中"
            error-text="封面暂不可用"
          />
          <view class="detail-hero__shade" />

          <view class="detail-hero__summary">
            <view class="detail-tag-row">
              <text class="detail-tag">{{ detail.categoryName || '课程' }}</text>
              <text v-if="detail.hot" class="detail-tag detail-tag--hot">热门</text>
              <text class="detail-tag">{{ detail.contentForm }}</text>
            </view>
            <view class="detail-title">{{ detail.title }}</view>
            <view class="detail-meta">{{ detail.teacherName }} · {{ detail.lessonCount }} 节课时 · {{ detail.buyCount }} 人学习</view>
            <view class="detail-price-row">
              <view class="detail-price">{{ priceText }}</view>
              <view class="detail-support">{{ detail.owned ? '已开放全部课时' : purchaseHint }}</view>
            </view>
            <view class="detail-rating-row">
              <view class="detail-stars">★★★★★</view>
              <text class="detail-rating-score">{{ detail.avgRating > 0 ? detail.avgRating.toFixed(1) : '--' }}</text>
              <text class="detail-rating-count">{{ detail.reviewCount }} 条评价</text>
            </view>
          </view>
        </view>

        <view class="detail-facts-card">
          <view v-for="fact in detailFacts" :key="fact.label" class="detail-fact">
            <text class="detail-fact__value">{{ fact.value }}</text>
            <text class="detail-fact__label">{{ fact.label }}</text>
          </view>
        </view>

        <view class="detail-note-card">
          <view class="block-title">课程亮点</view>
          <view class="detail-note-list">
            <view class="detail-note-item">支持 {{ detail.contentForm }} 内容形态，课程消费和学习路径更清晰。</view>
            <view class="detail-note-item">{{ detail.owned ? '已购后可直接进入学习页并保留学习进度。' : purchaseHint }}</view>
            <view class="detail-note-item">目录、试看和评价都在同一页完成，减少来回跳转。</view>
          </view>
        </view>

        <view class="relation-card">
          <view class="block-title">课程关系</view>
          <view class="block-desc">先收藏课程、再关注讲师，之后从消息中心或课程页都能更快回来。</view>
          <view class="relation-actions">
            <button class="secondary-btn compact-btn relation-btn" :disabled="favoriteSubmitting" @tap="handleToggleFavorite">
              {{ favoriteSubmitting ? '处理中' : detail.favorite ? '已收藏课程' : '收藏课程' }}
            </button>
            <button class="secondary-btn compact-btn relation-btn" :disabled="followSubmitting" @tap="handleToggleFollow">
              {{ followSubmitting ? '处理中' : detail.following ? '已关注讲师' : '关注讲师' }}
            </button>
            <button class="secondary-btn compact-btn relation-btn" :disabled="queueSubmitting || !detail.owned" @tap="handleQueueToggle">
              {{ queueSubmitting ? '处理中' : !detail.owned ? '购买后可加入' : queuedForLater ? '移出稍后学' : '加入稍后学' }}
            </button>
          </view>
        </view>

        <view class="teacher-card">
          <view class="teacher-card__head">
            <view>
              <view class="block-title">讲师关系</view>
              <view class="block-desc">{{ teacherRelationText }}</view>
            </view>
            <view class="teacher-card__status">
              <text class="teacher-card__pill">{{ detail.following ? '已关注' : '未关注' }}</text>
            </view>
          </view>

          <view class="teacher-card__profile">
            <view class="teacher-card__avatar">{{ teacherInitial }}</view>
            <view class="teacher-card__meta">
              <view class="teacher-card__name">{{ detail.teacherName }}</view>
              <view class="teacher-card__support">{{ detail.lessonCount }} 节课时 · {{ detail.buyCount }} 人学习</view>
            </view>
          </view>

          <view class="teacher-card__actions">
            <button class="ghost-btn compact-btn teacher-card__action-btn" @tap="goTeacherHome">讲师主页</button>
          </view>

          <view class="teacher-card__courses">
            <view class="teacher-card__courses-head">
              <text>同讲师其他课程</text>
              <text>{{ teacherCourses.length }} 门</text>
            </view>

            <StatePanel
              v-if="teacherCoursesLoading"
              tone="loading"
              title="正在同步讲师课程"
              description="同讲师其他公开课程正在整理。"
            />
            <view v-else-if="teacherCourses.length" class="teacher-course-list">
              <view
                v-for="item in teacherCourses"
                :key="item.id"
                class="teacher-course-item"
                @tap="goTeacherCourse(item.id)"
              >
                <view class="teacher-course-item__main">
                  <text class="teacher-course-item__title">{{ item.title }}</text>
                  <text class="teacher-course-item__meta">{{ item.lessonCount }} 节 · {{ item.buyCount }} 人学习</text>
                </view>
                <text class="teacher-course-item__price">{{ formatPrice(item.priceCent, item.payType, item.owned) }}</text>
              </view>
            </view>
            <view v-else class="teacher-card__empty">当前没有更多同讲师公开课程。</view>
          </view>
        </view>

        <view v-if="showPreviewCard" class="preview-card">
          <view class="block-title">试听体验</view>
          <view class="block-desc">{{ detail.owned ? '已购买课程开放完整学习内容。' : '未购买时仅开放可试看课时，购买后开放完整目录。' }}</view>

          <view v-if="previewLesson" class="preview-body">
            <video
              v-if="previewLesson.lessonType === 'VIDEO' && previewLesson.mediaUrl"
              class="media-box"
              :src="previewLesson.mediaUrl"
              controls
              object-fit="cover"
            />
            <iframe
              v-else-if="previewLesson.lessonType === 'VIDEO' && previewLesson.vodVideoId"
              :src="trialAliPlayerUrl"
              class="media-box external-preview-frame"
              allow="autoplay; fullscreen"
              allowfullscreen
            ></iframe>
            <video
              v-else-if="previewLesson.lessonType === 'AUDIO' && previewLesson.mediaUrl"
              class="media-box media-box--audio"
              :src="previewLesson.mediaUrl"
              controls
            />
            <rich-text
              v-else-if="previewLesson.lessonType === 'TEXT' && previewLesson.contentHtml"
                class="rich-preview"
                :nodes="previewLesson.contentHtml"
              />
            <view v-else-if="previewLesson.lessonType === 'EXTERNAL_VIDEO'" class="external-preview">
              <iframe
                v-if="previewEmbedUrl"
                :src="previewEmbedUrl"
                class="media-box external-preview-frame"
                allow="autoplay; fullscreen"
                allowfullscreen
              ></iframe>
              <view v-else class="fallback-preview">当前外链试听地址不可用。</view>
            </view>
            <view v-else class="fallback-preview">当前试看课时未配置可预览内容。</view>
            <view class="preview-caption">{{ previewLesson.title }}</view>
          </view>
          <view v-else class="fallback-preview">当前课程暂未开放可试听课时，购买后可查看完整目录。</view>

        </view>

        <view class="catalog-card">
          <view class="catalog-head">
            <view>
              <view class="block-title">课程目录</view>
              <view class="block-desc">总计 {{ lessonCatalog?.totalLessonCount || 0 }} 节，当前可见 {{ visibleLessonCount }} 节。</view>
            </view>
            <button class="ghost-btn compact-btn" @tap="goList">返回列表</button>
          </view>

          <view v-if="lessonCatalog?.list.length" class="lesson-list">
            <view v-for="item in lessonCatalog?.list" :key="item.id" class="lesson-row" @tap="selectLesson(item.id)">
              <view class="lesson-index">{{ item.sort + 1 }}</view>
              <view class="lesson-main">
                <view class="lesson-title">{{ item.title }}</view>
                <view class="lesson-meta">{{ lessonTypeLabel(item.lessonType) }} · {{ formatDuration(item.durationSec) }}</view>
              </view>
              <view class="lesson-side">{{ lessonAccessLabel(item.previewAvailable) }}</view>
            </view>
          </view>
          <StatePanel
            v-else
            tone="empty"
            title="暂无目录内容"
            description="教师端还没有配置已启用课时，或当前课程未开放试看。"
          />
        </view>

        <!-- 评价摘要卡片 -->
        <view class="review-summary-card">
          <view class="block-title">课程评价</view>
          <view class="review-summary-body">
            <view class="review-big-score">
              <text class="review-big-number">{{ reviewSummary.avgRating > 0 ? reviewSummary.avgRating.toFixed(1) : '--' }}</text>
              <text class="review-big-label">综合评分</text>
            </view>
            <view class="review-distribution">
              <view v-for="star in 5" :key="star" class="review-dist-row">
                <text class="review-dist-label">{{ 6 - star }} 星</text>
                <view class="review-dist-bar">
                  <view class="review-dist-fill" :style="{ width: barPercent(6 - star) }"></view>
                </view>
                <text class="review-dist-count">{{ reviewSummary.ratingDistribution[6 - star] || 0 }}</text>
              </view>
            </view>
          </view>
          <view class="review-summary-footer">
            <text>共 {{ reviewSummary.reviewCount }} 条评价</text>
            <button class="ghost-btn compact-btn" @tap="openReviewForm">写评价</button>
          </view>
        </view>

        <!-- 写评价表单 -->
        <view v-if="showReviewForm" class="review-form-card">
          <view class="block-title">写评价</view>
          <view class="review-form-stars">
            <text
              v-for="s in 5"
              :key="s"
              class="review-form-star"
              :class="{ 'review-form-star--active': s <= reviewForm.rating }"
              @tap="reviewForm.rating = s"
            >{{ s <= reviewForm.rating ? '★' : '☆' }}</text>
            <text class="review-form-star-label">{{ starText(reviewForm.rating) }}</text>
          </view>
          <view class="review-form-tags">
            <text
              v-for="tag in quickTags"
              :key="tag"
              class="review-form-tag"
              :class="{ 'review-form-tag--active': selectedTags.includes(tag) }"
              @tap="toggleTag(tag)"
            >{{ tag }}</text>
          </view>
          <textarea
            v-model="reviewForm.content"
            class="review-form-textarea"
            placeholder="说说你的学习感受（选填）"
            :maxlength="500"
          />
          <view v-if="reviewError" class="review-form-error">{{ reviewError }}</view>
          <view class="review-form-actions">
            <button class="secondary-btn compact-btn" @tap="closeReviewForm">取消</button>
            <button class="primary-btn compact-btn" :disabled="reviewSubmitting" @tap="submitReview">
              {{ reviewSubmitting ? '提交中' : '提交评价' }}
            </button>
          </view>
        </view>

        <view v-if="!showReviewForm && myReview && myReview.review" class="review-my-card">
          <view class="review-my-head">
            <text class="review-my-label">我的评价：</text>
            <text class="review-my-stars">{{ '★'.repeat(myReview.review.rating) }}{{ '☆'.repeat(5 - myReview.review.rating) }}</text>
          </view>
          <view v-if="splitTags(myReview.review.tags).length" class="review-my-tags">
            <text v-for="tag in splitTags(myReview.review.tags)" :key="tag" class="review-my-tag">{{ tag }}</text>
          </view>
          <text v-if="myReview.review.content" class="review-my-content">{{ myReview.review.content }}</text>
        </view>

        <!-- 评价列表 -->
        <view class="review-list-card">
          <view class="block-title">最新评价</view>
          <StatePanel
            v-if="reviewsLoading"
            tone="loading"
            title="加载评价中"
            description="课程评价数据正在同步。"
          />
          <StatePanel
            v-else-if="reviews.length === 0"
            tone="empty"
            title="暂无评价"
            description="还没有用户为这门课程留下评价。"
          />
          <view v-else class="review-items">
            <view v-for="item in reviews" :key="item.id" class="review-item">
              <view class="review-item-head">
                <text class="review-item-nickname">{{ item.nickname }}</text>
                <text class="review-item-stars">{{ '★'.repeat(item.rating) }}{{ '☆'.repeat(5 - item.rating) }}</text>
              </view>
              <view v-if="splitTags(item.tags).length" class="review-item-tags">
                <text v-for="tag in splitTags(item.tags)" :key="tag" class="review-item-tag">{{ tag }}</text>
              </view>
              <text v-if="item.content" class="review-item-content">{{ item.content }}</text>
              <text class="review-item-date">{{ item.createdAt }}</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <view v-if="showCartSuccess" class="cart-success-mask" @tap="closeCartSuccess">
      <view class="cart-success-panel" @tap.stop>
        <button class="cart-success-close" @tap="closeCartSuccess">×</button>
        <view class="cart-success-icon">✓</view>
        <view class="cart-success-title">成功加入购物车</view>
        <view class="cart-success-desc">
          当前课程已加入购物车
          <text class="cart-success-desc--accent"> 可稍后统一结算</text>
        </view>
        <view class="cart-success-actions">
          <button class="cart-success-primary" @tap="goCart">去购物车</button>
          <button class="cart-success-secondary" @tap="closeCartSuccess">继续购物</button>
        </view>
      </view>
    </view>

    <view v-if="detail" class="buy-bar">
      <view>
        <view class="buy-price">{{ priceText }}</view>
        <view class="buy-note">{{ buyNote }}</view>
      </view>
      <view class="buy-actions">
        <button
          v-if="!detail.owned"
          class="cart-btn"
          :class="{ 'cart-btn--joined': inCart }"
          :disabled="cartSubmitting"
          @tap="handleCartAction"
        >
          {{ cartSubmitting ? '加入中' : inCart ? '已加入' : '加入购物车' }}
        </button>
        <button class="buy-btn" :disabled="buySubmitting" @tap="handlePrimaryAction">
          {{ detail.owned ? '继续学习' : buySubmitting ? '跳转中' : '立即购买' }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { getCourseDetail, getCourseLessons, getTeacherCourseList } from '@/api/course'
import { addLearningQueueCourse, getLearningQueueStatus, removeLearningQueueCourse } from '@/api/learn'
import { addCartItem, getCartItems } from '@/api/order'
import { createReview, getMyReviewStatus, getReviewList, toggleFavorite, toggleFollow } from '@/api/interaction'
import { ApiError } from '@/api/http'
import StatePanel from '@/components/ui/StatePanel.vue'
import WyImage from '@/components/ui/WyImage.vue'
import { ACCESS_TOKEN_KEY } from '@/constants/storage'
import type { CourseCard, CourseDetail, CourseLessonCatalogResponse, MyReviewStatus, ReviewItem } from '@/types/api'
import { formatPriceCent } from '@/utils/trade'
import { buildQueryString, resolveApiBaseUrl } from '@/utils/url'

const courseId = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const detail = ref<CourseDetail | null>(null)
const lessonCatalog = ref<CourseLessonCatalogResponse | null>(null)
const inCart = ref(false)
const cartSubmitting = ref(false)
const buySubmitting = ref(false)
const showCartSuccess = ref(false)
const favoriteSubmitting = ref(false)
const followSubmitting = ref(false)
const queueSubmitting = ref(false)
const queuedForLater = ref(false)
const teacherCoursesLoading = ref(false)
const teacherCourses = ref<CourseCard[]>([])

let paymentEnvironmentHint = '当前环境可用支付宝支付，可直接继续下单。'

// 评价系统状态
const reviewsLoading = ref(false)
const reviewSubmitting = ref(false)
const reviewError = ref('')
const reviews = ref<ReviewItem[]>([])
const myReview = ref<MyReviewStatus | null>(null)
const reviewSummary = ref({ avgRating: 0, reviewCount: 0, ratingDistribution: {} as Record<number, number> })
const showReviewForm = ref(false)
const reviewForm = ref({ rating: 5, content: '' })
const selectedTags = ref<string[]>([])
const quickTags = ['通俗易懂', '干货满满', '实战性强', '逻辑清晰', '资料齐全']

const selectedPreviewLessonId = ref(0)
const previewLessons = computed(() => {
  const list = lessonCatalog.value?.list || []
  return list.filter((item) => item.previewAvailable)
})
const previewLesson = computed(() => {
  const source = previewLessons.value
  if (!source.length) {
    return null
  }
  if (selectedPreviewLessonId.value) {
    const matched = source.find((item) => item.id === selectedPreviewLessonId.value)
    if (matched) {
      return matched
    }
  }
  return source[0] || null
})
const showPreviewCard = computed(() => {
  const detailPreviewCount = detail.value?.previewLessonCount || 0
  const catalogPreviewCount = lessonCatalog.value?.previewLessonCount || 0
  return Math.max(detailPreviewCount, catalogPreviewCount) > 0
})
const previewEmbedUrl = computed(() => previewLesson.value?.externalUrl || '')
const trialAliPlayerUrl = computed(() => {
  if (!previewLesson.value?.vodVideoId) {
    return ''
  }
  return `/static/trial-aliplayer.html?${buildQueryString({
    lessonId: previewLesson.value.id,
    apiBase: resolveApiBaseUrl(),
    v: '2026-05-01-subtitle-overlay',
  })}`
})
const priceText = computed(() => (detail.value ? formatPriceCent(detail.value.priceCent) : ''))
const visibleLessonCount = computed(() => {
  const list = lessonCatalog.value?.list || []
  return list.filter((item) => item.previewAvailable).length
})
const detailFacts = computed(() => {
  if (!detail.value) {
    return []
  }
  return [
    { label: '课程课时', value: `${detail.value.lessonCount}` },
    { label: '学习人数', value: `${detail.value.buyCount}` },
    { label: '可试看', value: `${detail.value.previewLessonCount}` },
  ]
})
const buyNote = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.owned) {
    return detail.value.priceCent > 0 ? '已购买，可直接进入学习' : '免费课程，可直接学习'
  }
  return paymentEnvironmentHint
})
const purchaseHint = computed(() => {
  if (!detail.value) {
    return ''
  }
  if (detail.value.owned) {
    return '已开放全部课时'
  }
  return detail.value.previewLessonCount > 0 ? '未购买仅开放试看课时' : '未购买暂不可查看课时'
})
const teacherInitial = computed(() => detail.value?.teacherName?.slice(0, 1) || '讲')
const teacherRelationText = computed(() => {
  if (!detail.value) {
    return ''
  }
  return detail.value.following
    ? '你已经关注这位讲师，后续相关课程和互动消息会更容易回到主链路。'
    : '如果你认可这门课，可以先关注讲师，后续同讲师课程和直播更容易持续跟进。'
})

onLoad(async (query) => {
  courseId.value = Number(query?.id || 0)
  if (!courseId.value) {
    errorMsg.value = '缺少课程编号，无法打开详情。'
    loading.value = false
    return
  }
  await loadDetail()
})

onShow(() => {
  loadCartState()
  loadQueueStatus()
})

async function loadDetail() {
  if (!courseId.value) {
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    const [course, lessons] = await Promise.all([
      getCourseDetail(courseId.value),
      getCourseLessons(courseId.value),
    ])
    detail.value = course
    lessonCatalog.value = lessons
    selectedPreviewLessonId.value = lessons.list.find((item) => item.previewAvailable)?.id || 0
    void loadTeacherCourses(course.teacherId, course.id)
    void loadQueueStatus()
    loadReviews()
    loadMyReview()
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '课程详情加载失败'
  } finally {
    loading.value = false
  }
}

async function loadTeacherCourses(teacherId: number, excludeCourseId: number) {
  teacherCoursesLoading.value = true
  try {
    const response = await getTeacherCourseList(teacherId, excludeCourseId, 1, 4)
    teacherCourses.value = response.list
  } catch {
    teacherCourses.value = []
  } finally {
    teacherCoursesLoading.value = false
  }
}

function selectLesson(lessonId: number) {
  const lesson = lessonCatalog.value?.list.find((item) => item.id === lessonId)
  if (!lesson) {
    return
  }
  if (detail.value?.owned) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${courseId.value}&lessonId=${lessonId}` })
    return
  }
  if (!lesson.previewAvailable) {
    uni.showToast({ title: '当前课时未开放试看', icon: 'none' })
    return
  }
  selectedPreviewLessonId.value = lessonId
  uni.showToast({ title: `已切换到：${lesson.title}`, icon: 'none' })
}

function handlePrimaryAction() {
  if (detail.value?.owned) {
    uni.navigateTo({ url: `/pages/learn/study?courseId=${courseId.value}` })
    return
  }
  if (!courseId.value) {
    return
  }
  buySubmitting.value = true
  uni.navigateTo({
    url: `/pages/order/confirm?source=direct&courseId=${courseId.value}`,
    complete: () => {
      buySubmitting.value = false
    },
  })
}

function handleCartAction() {
  if (inCart.value) {
    goCart()
    return
  }
  handleAddToCart()
}

async function handleAddToCart() {
  if (!detail.value || detail.value.owned || cartSubmitting.value) {
    return
  }
  cartSubmitting.value = true
  try {
    await addCartItem(detail.value.id)
    inCart.value = true
    showCartSuccess.value = true
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '加入购物车失败', icon: 'none' })
  } finally {
    cartSubmitting.value = false
  }
}

function ensureSignedIn() {
  if (uni.getStorageSync(ACCESS_TOKEN_KEY)) {
    return true
  }
  uni.navigateTo({ url: '/pages/login/index' })
  return false
}

async function handleToggleFavorite() {
  if (!detail.value || favoriteSubmitting.value) {
    return
  }
  if (!ensureSignedIn()) {
    return
  }
  favoriteSubmitting.value = true
  try {
    const response = await toggleFavorite(detail.value.id)
    detail.value = {
      ...detail.value,
      favorite: response.active,
    }
    uni.showToast({ title: response.active ? '已收藏课程' : '已取消收藏', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '操作失败', icon: 'none' })
  } finally {
    favoriteSubmitting.value = false
  }
}

async function handleToggleFollow() {
  if (!detail.value || followSubmitting.value) {
    return
  }
  if (!ensureSignedIn()) {
    return
  }
  followSubmitting.value = true
  try {
    const response = await toggleFollow(detail.value.teacherId)
    detail.value = {
      ...detail.value,
      following: response.active,
    }
    uni.showToast({ title: response.active ? '已关注讲师' : '已取消关注', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '操作失败', icon: 'none' })
  } finally {
    followSubmitting.value = false
  }
}

async function loadQueueStatus() {
  if (!courseId.value || !uni.getStorageSync(ACCESS_TOKEN_KEY)) {
    queuedForLater.value = false
    return
  }
  try {
    const response = await getLearningQueueStatus(courseId.value)
    queuedForLater.value = response.active
  } catch {
    queuedForLater.value = false
  }
}

async function handleQueueToggle() {
  if (!courseId.value || queueSubmitting.value || !detail.value) {
    return
  }
  if (!ensureSignedIn()) {
    return
  }
  if (!detail.value.owned) {
    uni.showToast({ title: '请先购买课程后再加入稍后学', icon: 'none' })
    return
  }
  queueSubmitting.value = true
  try {
    const response = queuedForLater.value
      ? await removeLearningQueueCourse(courseId.value)
      : await addLearningQueueCourse(courseId.value)
    queuedForLater.value = response.active
    uni.showToast({
      title: response.active ? '已加入稍后学' : '已移出稍后学',
      icon: 'none',
    })
  } catch (error) {
    uni.showToast({ title: error instanceof ApiError ? error.message : '操作失败', icon: 'none' })
  } finally {
    queueSubmitting.value = false
  }
}

function closeCartSuccess() {
  showCartSuccess.value = false
}

function goList() {
  uni.navigateBack({
    fail: () => uni.reLaunch({ url: '/pages/course/list' }),
  })
}

function formatDuration(value: number) {
  if (!value) {
    return '时长待补充'
  }
  const minute = Math.floor(value / 60)
  const second = value % 60
  return `${minute}分${String(second).padStart(2, '0')}秒`
}

function lessonTypeLabel(value: string) {
  switch (value) {
    case 'VIDEO':
      return '视频课'
    case 'AUDIO':
      return '音频课'
    case 'TEXT':
      return '图文课'
    case 'LIVE':
      return '直播课'
    case 'EXTERNAL_VIDEO':
      return '外链视频课'
    default:
      return value
  }
}

function lessonAccessLabel(previewAvailable: boolean) {
  if (detail.value?.owned) {
    return '可学习'
  }
  return previewAvailable ? '可试看' : '已锁定'
}

function starText(rating: number) {
  const map: Record<number, string> = { 1: '非常差', 2: '差', 3: '一般', 4: '推荐', 5: '强烈推荐' }
  return map[rating] || ''
}

function barPercent(star: number) {
  const max = Math.max(...Object.values(reviewSummary.value.ratingDistribution), 1)
  return `${((reviewSummary.value.ratingDistribution[star] || 0) / max) * 100}%`
}

function splitTags(tags: string | null | undefined) {
  if (!tags) return []
  return tags.split(',').map((t) => t.trim()).filter(Boolean)
}

async function loadReviews() {
  if (!courseId.value) return
  reviewsLoading.value = true
  try {
    const res = await getReviewList(courseId.value)
    reviews.value = res.list
    reviewSummary.value = {
      avgRating: res.avgRating,
      reviewCount: res.reviewCount,
      ratingDistribution: res.ratingDistribution,
    }
  } catch {
    // 静默失败
  } finally {
    reviewsLoading.value = false
  }
}

async function loadMyReview() {
  if (!courseId.value || !uni.getStorageSync(ACCESS_TOKEN_KEY)) return
  try {
    myReview.value = await getMyReviewStatus(courseId.value)
  } catch {
    myReview.value = null
  }
}

function openReviewForm() {
  reviewForm.value = { rating: 5, content: '' }
  selectedTags.value = []
  reviewError.value = ''
  showReviewForm.value = true
}

function closeReviewForm() {
  showReviewForm.value = false
}

function toggleTag(tag: string) {
  const idx = selectedTags.value.indexOf(tag)
  if (idx >= 0) {
    selectedTags.value.splice(idx, 1)
  } else {
    selectedTags.value.push(tag)
  }
}

async function submitReview() {
  if (!courseId.value || reviewSubmitting.value) return
  reviewError.value = ''
  reviewSubmitting.value = true
  try {
    await createReview({
      courseId: courseId.value,
      rating: reviewForm.value.rating,
      tags: selectedTags.value.join(','),
      content: reviewForm.value.content,
    })
    showReviewForm.value = false
    await Promise.all([loadReviews(), loadMyReview()])
  } catch (error) {
    reviewError.value = error instanceof ApiError ? error.message : '提交评价失败'
  } finally {
    reviewSubmitting.value = false
  }
}

async function loadCartState() {
  if (!uni.getStorageSync(ACCESS_TOKEN_KEY)) {
    inCart.value = false
    return
  }
  try {
    const cart = await getCartItems()
    inCart.value = cart.list.some((item) => item.courseId === courseId.value)
  } catch {
    inCart.value = false
  }
}

function goCart() {
  closeCartSuccess()
  uni.navigateTo({ url: '/pages/cart/index' })
}

function goTeacherCourse(targetCourseId: number) {
  if (!targetCourseId || targetCourseId === courseId.value) {
    return
  }
  uni.navigateTo({ url: `/pages/course/detail?id=${targetCourseId}` })
}

function goTeacherHome() {
  if (!detail.value?.teacherId) {
    return
  }
  uni.navigateTo({ url: `/pages/teacher/detail?id=${detail.value.teacherId}` })
}

function formatPrice(priceCent: number, payType: 'FREE' | 'PAID', owned = false) {
  if (owned) {
    return '已购'
  }
  if (payType === 'FREE' || priceCent <= 0) {
    return '免费'
  }
  return formatPriceCent(priceCent)
}
</script>

<style scoped lang="scss">
.course-detail-page {
  min-height: 100vh;
  padding-bottom: 168rpx;
}

.detail-hero {
  position: relative;
  overflow: hidden;
  margin: -28rpx -28rpx 0;
  border-radius: 0 0 44rpx 44rpx;
}

.detail-cover {
  width: 100%;
  height: 500rpx;
  background: #fff0e7;
}

.detail-hero__shade {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(37, 20, 14, 0.08), rgba(37, 20, 14, 0.72));
}

.detail-hero__summary {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 34rpx 28rpx 30rpx;
}

.detail-tag-row {
  display: flex;
  gap: 12rpx;
  flex-wrap: wrap;
}

.detail-tag {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  color: rgba(255, 248, 242, 0.9);
  font-size: 22rpx;
  font-weight: 700;
}

.detail-tag--hot {
  background: rgba(255, 163, 73, 0.92);
  color: #ffffff;
}

.detail-title {
  margin-top: 18rpx;
  color: #ffffff;
  font-size: 44rpx;
  font-weight: 900;
  line-height: 1.24;
}

.detail-meta {
  margin-top: 12rpx;
  color: rgba(255, 247, 239, 0.86);
  font-size: 24rpx;
}

.detail-price-row {
  display: flex;
  justify-content: space-between;
  gap: 18rpx;
  margin-top: 22rpx;
  align-items: end;
}

.detail-price {
  color: #fff2c2;
  font-size: 48rpx;
  font-weight: 900;
}

.detail-support {
  max-width: 320rpx;
  color: rgba(255, 247, 239, 0.88);
  font-size: 22rpx;
  line-height: 1.55;
  text-align: right;
}

.detail-rating-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-top: 18rpx;
}

.detail-stars {
  color: #ffd04f;
  font-size: 26rpx;
  letter-spacing: 2rpx;
}

.detail-rating-score {
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 900;
}

.detail-rating-count {
  color: rgba(255, 247, 239, 0.84);
  font-size: 22rpx;
}

.detail-facts-card,
.detail-note-card,
.relation-card,
.teacher-card,
.preview-card,
.catalog-card,
.review-summary-card,
.review-form-card,
.review-my-card,
.review-list-card {
  margin-top: 24rpx;
  padding: 28rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow-soft);
}

.detail-facts-card {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
}

.detail-fact {
  padding: 18rpx 16rpx;
  border-radius: 24rpx;
  background: #fff7f3;
  text-align: center;
}

.detail-fact__value {
  display: block;
  color: var(--wy-accent);
  font-size: 34rpx;
  font-weight: 900;
}

.detail-fact__label {
  display: block;
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
}

.block-title {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.block-desc {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.6;
}

.detail-note-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 20rpx;
}

.relation-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16rpx;
  margin-top: 22rpx;
}

.relation-btn {
  width: 100%;
}

.detail-note-item {
  position: relative;
  padding-left: 24rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.7;
}

.detail-note-item::before {
  content: '';
  position: absolute;
  left: 0;
  top: 14rpx;
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--wy-secondary), var(--wy-accent));
}

.teacher-card__head,
.teacher-card__profile,
.teacher-course-item {
  display: flex;
}

.teacher-card__head {
  justify-content: space-between;
  gap: 18rpx;
  align-items: start;
}

.teacher-card__pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 56rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
}

.teacher-card__profile {
  gap: 16rpx;
  align-items: center;
  margin-top: 22rpx;
  padding: 20rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.teacher-card__avatar {
  display: flex;
  width: 88rpx;
  height: 88rpx;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 34rpx;
  font-weight: 900;
  flex-shrink: 0;
}

.teacher-card__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 16rpx;
}

.teacher-card__action-btn {
  min-width: 180rpx;
}

.teacher-card__meta {
  min-width: 0;
  flex: 1;
}

.teacher-card__name {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 900;
}

.teacher-card__support,
.teacher-course-item__meta,
.teacher-card__empty,
.teacher-card__courses-head {
  color: var(--wy-muted);
  font-size: 23rpx;
}

.teacher-card__support {
  margin-top: 8rpx;
}

.teacher-card__courses {
  margin-top: 24rpx;
}

.teacher-card__courses-head {
  display: flex;
  justify-content: space-between;
  gap: 16rpx;
  align-items: center;
}

.teacher-course-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 18rpx;
}

.teacher-course-item {
  gap: 18rpx;
  align-items: center;
  justify-content: space-between;
  padding: 18rpx 20rpx;
  border-radius: 22rpx;
  background: #fff7f3;
}

.teacher-course-item__main {
  min-width: 0;
  flex: 1;
}

.teacher-course-item__title {
  color: var(--wy-ink);
  font-size: 27rpx;
  font-weight: 800;
  line-height: 1.45;
}

.teacher-course-item__meta {
  display: block;
  margin-top: 8rpx;
}

.teacher-course-item__price {
  color: var(--wy-accent);
  font-size: 24rpx;
  font-weight: 800;
  flex-shrink: 0;
}

.teacher-card__empty {
  margin-top: 18rpx;
  padding: 20rpx;
  border-radius: 22rpx;
  background: #fff7f3;
}

.preview-body {
  margin-top: 22rpx;
}

.media-box {
  width: 100%;
  height: 380rpx;
  border-radius: 28rpx;
  background: #1f1713;
}

.media-box--audio {
  height: 160rpx;
}

.external-preview-frame {
  border: 0;
}

.rich-preview,
.fallback-preview {
  min-height: 220rpx;
  margin-top: 12rpx;
  padding: 24rpx;
  border-radius: 24rpx;
  background: #fff7f3;
  color: var(--wy-ink);
  font-size: 27rpx;
  line-height: 1.7;
}

.preview-caption {
  margin-top: 16rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.catalog-head {
  display: flex;
  justify-content: space-between;
  gap: 18rpx;
  align-items: end;
}

.compact-btn {
  min-width: 148rpx;
  min-height: 70rpx;
  font-size: 24rpx;
  line-height: 70rpx;
}

.lesson-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 20rpx;
}

.lesson-row {
  display: flex;
  gap: 18rpx;
  align-items: center;
  padding: 18rpx;
  border-radius: 24rpx;
  background: #fff7f3;
  transition: transform 180ms ease, box-shadow 180ms ease;
}

.lesson-row:active {
  transform: scale(0.99);
  box-shadow: 0 12rpx 24rpx rgba(183, 96, 61, 0.12);
}

.lesson-index {
  display: flex;
  width: 58rpx;
  height: 58rpx;
  align-items: center;
  justify-content: center;
  border-radius: 18rpx;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 23rpx;
  font-weight: 800;
}

.lesson-main {
  flex: 1;
  min-width: 0;
}

.lesson-title {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.lesson-meta {
  margin-top: 8rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.lesson-side {
  color: var(--wy-accent);
  font-size: 22rpx;
  font-weight: 800;
}

.review-summary-body {
  display: flex;
  gap: 32rpx;
  margin-top: 22rpx;
  align-items: center;
}

.review-big-score {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 160rpx;
}

.review-big-number {
  color: var(--wy-ink);
  font-size: 72rpx;
  font-weight: 900;
  line-height: 1;
}

.review-big-label {
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.review-distribution {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.review-dist-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.review-dist-label {
  color: var(--wy-muted);
  font-size: 22rpx;
  min-width: 48rpx;
}

.review-dist-bar {
  flex: 1;
  height: 16rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  overflow: hidden;
}

.review-dist-fill {
  height: 100%;
  border-radius: 999rpx;
  background: linear-gradient(90deg, #ffb35f, var(--wy-accent));
  transition: width 320ms ease;
}

.review-dist-count {
  color: var(--wy-muted);
  font-size: 22rpx;
  min-width: 36rpx;
  text-align: right;
}

.review-summary-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 22rpx;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.review-form-stars {
  display: flex;
  align-items: center;
  gap: 8rpx;
  margin-top: 20rpx;
}

.review-form-star {
  font-size: 48rpx;
  color: #d7c9c0;
  transition: color 140ms ease, transform 140ms ease;
}

.review-form-star--active {
  color: #ffb35f;
  transform: scale(1.08);
}

.review-form-star-label {
  margin-left: 14rpx;
  color: var(--wy-muted);
  font-size: 26rpx;
}

.review-form-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-top: 22rpx;
}

.review-form-tag {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.1);
  background: #fff7f3;
  color: var(--wy-muted);
  font-size: 24rpx;
  transition: background 180ms ease, color 180ms ease, border-color 180ms ease;
}

.review-form-tag--active {
  border-color: rgba(251, 84, 79, 0.28);
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
}

.review-form-textarea {
  width: 100%;
  min-height: 180rpx;
  margin-top: 22rpx;
  padding: 20rpx;
  border-radius: 22rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.1);
  background: #fffaf7;
  font-size: 28rpx;
  color: var(--wy-ink);
}

.review-form-error {
  margin-top: 14rpx;
  color: var(--wy-warn);
  font-size: 24rpx;
}

.review-form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 18rpx;
  margin-top: 22rpx;
}

.review-my-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
}

.review-my-label {
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 800;
}

.review-my-stars {
  color: #ffb35f;
  font-size: 26rpx;
}

.review-my-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
}

.review-my-tag {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 24rpx;
}

.review-my-content {
  display: block;
  margin-top: 10rpx;
  color: var(--wy-muted);
  font-size: 26rpx;
  line-height: 1.6;
}

.review-items {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
  margin-top: 18rpx;
}

.review-item {
  padding: 20rpx;
  border-radius: 24rpx;
  background: #fff7f3;
}

.review-item-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.review-item-nickname {
  color: var(--wy-ink);
  font-size: 26rpx;
  font-weight: 800;
}

.review-item-stars {
  color: #ffb35f;
  font-size: 22rpx;
}

.review-item-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
}

.review-item-tag {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  font-size: 22rpx;
}

.review-item-content {
  display: block;
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 26rpx;
  line-height: 1.6;
}

.review-item-date {
  display: block;
  margin-top: 10rpx;
  color: #ae9b91;
  font-size: 22rpx;
}

.cart-success-mask {
  position: fixed;
  inset: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32rpx;
  background: rgba(37, 20, 14, 0.28);
  animation: fade-in 180ms ease;
}

.cart-success-panel {
  position: relative;
  width: 100%;
  max-width: 620rpx;
  padding: 42rpx 36rpx 34rpx;
  border-radius: 40rpx;
  background:
    radial-gradient(circle at top left, rgba(255, 201, 84, 0.18), transparent 24%),
    radial-gradient(circle at 100% 100%, rgba(255, 109, 0, 0.1), transparent 30%),
    rgba(255, 255, 255, 0.98);
  box-shadow: 0 32rpx 88rpx rgba(183, 96, 61, 0.18);
  animation: panel-pop 260ms cubic-bezier(0.22, 1, 0.36, 1);
}

.cart-success-close {
  position: absolute;
  top: 16rpx;
  right: 16rpx;
  width: 72rpx;
  height: 72rpx;
  border-radius: 999rpx;
  background: transparent;
  color: var(--wy-ink);
  font-size: 46rpx;
  line-height: 72rpx;
}

.cart-success-icon {
  display: flex;
  width: 86rpx;
  height: 86rpx;
  align-items: center;
  justify-content: center;
  margin: 0 auto;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #28b175, #18985f);
  box-shadow: 0 16rpx 34rpx rgba(34, 197, 94, 0.24);
  color: #fff;
  font-size: 46rpx;
  font-weight: 800;
}

.cart-success-title {
  margin-top: 26rpx;
  text-align: center;
  color: var(--wy-ink);
  font-size: 48rpx;
  font-weight: 900;
}

.cart-success-desc {
  margin-top: 14rpx;
  text-align: center;
  color: #98887f;
  font-size: 28rpx;
  line-height: 1.6;
}

.cart-success-desc--accent {
  color: var(--wy-accent);
  font-weight: 700;
}

.cart-success-actions {
  display: flex;
  justify-content: center;
  gap: 18rpx;
  margin-top: 34rpx;
}

.cart-success-primary,
.cart-success-secondary {
  min-width: 180rpx;
  min-height: 88rpx;
  padding: 0 28rpx;
  border-radius: 24rpx;
  font-size: 30rpx;
  line-height: 88rpx;
}

.cart-success-primary {
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  box-shadow: 0 14rpx 30rpx rgba(251, 84, 79, 0.22);
}

.cart-success-secondary {
  border: 1rpx solid rgba(119, 69, 41, 0.12);
  background: #fff;
  color: var(--wy-ink);
}

.buy-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  padding: 22rpx 28rpx calc(22rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid rgba(119, 69, 41, 0.08);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(24rpx);
  box-shadow: 0 -16rpx 42rpx rgba(183, 96, 61, 0.08);
}

.buy-price {
  color: var(--wy-accent);
  font-size: 38rpx;
  font-weight: 900;
}

.buy-note {
  margin-top: 6rpx;
  color: var(--wy-muted);
  font-size: 23rpx;
}

.buy-actions {
  display: flex;
  gap: 14rpx;
  align-items: center;
}

.cart-btn {
  min-width: 188rpx;
  min-height: 92rpx;
  padding: 0 28rpx;
  border-radius: 999rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.12);
  background: #fff8f5;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 92rpx;
}

.cart-btn--joined {
  border-color: rgba(251, 84, 79, 0.18);
  background: rgba(251, 84, 79, 0.1);
  color: var(--wy-accent);
  box-shadow: 0 10rpx 24rpx rgba(251, 84, 79, 0.12);
}

.buy-btn {
  min-width: 220rpx;
  min-height: 92rpx;
  padding: 0 34rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
  color: #fff;
  font-size: 28rpx;
  line-height: 92rpx;
  box-shadow: 0 16rpx 30rpx rgba(251, 84, 79, 0.22);
}

@keyframes fade-in {
  from {
    opacity: 0;
  }

  to {
    opacity: 1;
  }
}

@keyframes panel-pop {
  from {
    opacity: 0;
    transform: translateY(26rpx) scale(0.94);
  }

  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}
</style>
