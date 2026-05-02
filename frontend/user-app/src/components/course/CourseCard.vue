<template>
  <view class="course-card" :class="`course-card--${variant}`" @tap="$emit('select')">
    <WyImage
      class="course-cover"
      :class="`course-cover--${variant}`"
      :src="course.coverUrl"
      mode="aspectFill"
      loading-text="封面加载中"
      error-text="封面暂不可用"
    />

    <view class="course-body">
      <view class="course-head">
        <view class="course-meta">
          <text class="course-badge course-badge--type">{{ contentFormText }}</text>
          <text v-if="course.hot" class="course-badge course-badge--hot">热门</text>
          <text v-if="course.categoryName" class="course-badge">{{ course.categoryName }}</text>
        </view>
        <text class="course-price">{{ priceText }}</text>
      </view>

      <view class="course-title">{{ course.title }}</view>
      <view class="course-summary">{{ summaryText }}</view>

      <view v-if="showRating" class="course-rating">
        <text class="course-rating__stars">{{ ratingStars }}</text>
        <text class="course-rating__score">{{ ratingText }}</text>
        <text class="course-rating__count">{{ ratingCountText }}</text>
      </view>

      <view class="course-footer">
        <view class="course-teacher-row">
          <view v-if="showTeacherAvatar" class="course-teacher-avatar">{{ teacherInitial }}</view>
          <text class="course-teacher">{{ course.teacherName }}</text>
        </view>
        <text class="course-side">{{ course.lessonCount }} 节 · {{ buyCountText }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import WyImage from '@/components/ui/WyImage.vue'
import type { CourseCard } from '@/types/api'
import { formatCoursePrice } from '@/utils/trade'

defineEmits<{
  (event: 'select'): void
}>()

const props = withDefaults(defineProps<{
  course: CourseCard
  variant?: 'standard' | 'list'
  showRating?: boolean
  showTeacherAvatar?: boolean
}>(), {
  variant: 'standard',
  showRating: true,
  showTeacherAvatar: true,
})

const priceText = computed(() => formatCoursePrice(props.course.priceCent, props.course.payType, props.course.owned))
const buyCountText = computed(() => props.course.buyCount > 999 ? `${(props.course.buyCount / 1000).toFixed(1)}k 学习` : `${props.course.buyCount} 人学习`)
const teacherInitial = computed(() => props.course.teacherName.slice(0, 1))
const contentFormText = computed(() => {
  switch (props.course.contentForm) {
    case 'TEXT':
      return '图文'
    case 'VIDEO':
      return '视频'
    case 'AUDIO':
      return '音频'
    default:
      return props.course.contentForm || '课程'
  }
})
const summaryText = computed(() => {
  if (props.course.owned) {
    return '已购课程，可直接继续学习'
  }
  if (props.course.trialEnabled) {
    return `${contentFormText.value}内容 · 支持试听`
  }
  return `${contentFormText.value}内容 · 适合系统学习`
})
const ratingStars = computed(() => {
  const starCount = Math.max(0, Math.min(5, Math.round(props.course.avgRating || 0)))
  return `${'★'.repeat(starCount)}${'☆'.repeat(5 - starCount)}`
})
const ratingText = computed(() => props.course.reviewCount > 0 ? props.course.avgRating.toFixed(1) : '暂无评分')
const ratingCountText = computed(() => props.course.reviewCount > 0 ? `(${props.course.reviewCount})` : '正在上新')
</script>

<style scoped lang="scss">
.course-card {
  display: grid;
  gap: 20rpx;
  padding: 20rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 32rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 163, 73, 0.08), transparent 24%),
    rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow-soft);
}

.course-card--standard,
.course-card--list {
  grid-template-columns: 212rpx minmax(0, 1fr);
}

.course-cover {
  width: 212rpx;
  height: 160rpx;
  border-radius: 24rpx;
  background: #fff0e7;
}

.course-cover--list {
  height: 148rpx;
}

.course-body {
  min-width: 0;
}

.course-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14rpx;
}

.course-meta {
  display: flex;
  gap: 10rpx;
  flex-wrap: wrap;
}

.course-badge {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(251, 84, 79, 0.08);
  color: var(--wy-muted);
  font-size: 20rpx;
  font-weight: 700;
}

.course-badge--type {
  background: rgba(37, 25, 21, 0.06);
  color: #6f5c52;
}

.course-badge--hot {
  background: rgba(255, 163, 73, 0.18);
  color: #e36c28;
}

.course-price {
  flex: none;
  color: var(--wy-accent);
  font-size: 32rpx;
  font-weight: 900;
  line-height: 1.1;
  text-align: right;
}

.course-title {
  margin-top: 14rpx;
  color: var(--wy-ink);
  font-size: 31rpx;
  font-weight: 900;
  line-height: 1.38;
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.course-summary {
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.55;
}

.course-rating {
  display: flex;
  align-items: center;
  gap: 8rpx;
  margin-top: 12rpx;
}

.course-rating__stars {
  color: #ffb35f;
  font-size: 22rpx;
  letter-spacing: 2rpx;
}

.course-rating__score {
  color: var(--wy-accent);
  font-size: 24rpx;
  font-weight: 900;
}

.course-rating__count {
  color: #aa988d;
  font-size: 20rpx;
}

.course-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  margin-top: 16rpx;
}

.course-teacher-row {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 10rpx;
}

.course-teacher-avatar {
  display: flex;
  width: 36rpx;
  height: 36rpx;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: linear-gradient(145deg, #7d8eff, #6f72ff);
  color: #ffffff;
  font-size: 18rpx;
  font-weight: 800;
  box-shadow: 0 8rpx 16rpx rgba(111, 114, 255, 0.16);
}

.course-teacher {
  min-width: 0;
  color: #64564f;
  font-size: 23rpx;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.course-side {
  flex: none;
  color: var(--wy-muted);
  font-size: 21rpx;
  text-align: right;
}
</style>
