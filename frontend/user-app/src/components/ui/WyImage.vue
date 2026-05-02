<template>
  <view class="wy-image" :class="statusClass" :style="rootStyle" @tap="retry">
    <image
      v-if="displaySrc"
      :key="imageKey"
      class="wy-image-native"
      :src="displaySrc"
      :mode="mode"
      :lazy-load="lazyLoad"
      @load="handleLoad"
      @error="handleError"
    />

    <view v-if="status !== 'loaded'" class="wy-image-state">
      <view v-if="status === 'loading'" class="wy-image-loader" />
      <view v-else class="wy-image-error-icon">
        <view class="wy-image-error-sun" />
        <view class="wy-image-error-mountain" />
      </view>
      <text class="wy-image-state-text">
        {{ status === 'loading' ? loadingText : errorText }}
      </text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { resolveImageUrl, type MediaFallback } from '@/utils/media'

const props = withDefaults(
  defineProps<{
    src?: string
    mode?: string
    loadingText?: string
    errorText?: string
    radius?: string
    lazyLoad?: boolean
    fallback?: MediaFallback
  }>(),
  {
    src: '',
    mode: 'aspectFill',
    loadingText: '加载中',
    errorText: '图片暂不可用',
    radius: '',
    lazyLoad: true,
    fallback: 'image',
  }
)

const status = ref<'loading' | 'loaded' | 'error'>('loading')
const retryCount = ref(0)

const displaySrc = computed(() => resolveImageUrl(props.src, props.fallback))
const imageKey = computed(() => `${displaySrc.value}-${retryCount.value}`)
const statusClass = computed(() => ({
  'wy-image--loading': status.value === 'loading',
  'wy-image--loaded': status.value === 'loaded',
  'wy-image--error': status.value === 'error',
}))
const rootStyle = computed(() => (props.radius ? { borderRadius: props.radius } : undefined))

watch(
  () => displaySrc.value,
  (value) => {
    retryCount.value = 0
    status.value = value ? 'loading' : 'error'
  }
)

function handleLoad() {
  status.value = 'loaded'
}

function handleError() {
  status.value = 'error'
}

function retry() {
  if (status.value !== 'error' || !displaySrc.value) {
    return
  }
  status.value = 'loading'
  retryCount.value += 1
}
</script>

<style scoped lang="scss">
.wy-image {
  position: relative;
  display: block;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background:
    radial-gradient(circle at 22% 18%, rgba(255, 255, 255, 0.95), transparent 22%),
    linear-gradient(135deg, #fff2ea 0%, #fffaf7 48%, #ffe8dd 100%);
}

.wy-image::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: 1;
  background: linear-gradient(
    105deg,
    transparent 0%,
    transparent 32%,
    rgba(255, 255, 255, 0.72) 48%,
    transparent 64%,
    transparent 100%
  );
  transform: translateX(-120%);
  animation: wy-image-shimmer 1.55s ease-in-out infinite;
}

.wy-image--loaded::before,
.wy-image--error::before {
  display: none;
}

.wy-image-native {
  position: absolute;
  inset: 0;
  z-index: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  transition: opacity 180ms ease;
}

.wy-image--loaded .wy-image-native {
  opacity: 1;
}

.wy-image-state {
  position: absolute;
  inset: 0;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 12rpx;
  color: #8090a5;
  text-align: center;
}

.wy-image-loader {
  width: 38rpx;
  height: 38rpx;
  border: 5rpx solid rgba(251, 84, 79, 0.14);
  border-top-color: var(--wy-accent);
  border-right-color: #ff9d6d;
  border-radius: 50%;
  box-shadow: 0 8rpx 20rpx rgba(251, 84, 79, 0.14);
  animation: wy-image-spin 0.86s linear infinite;
}

.wy-image-error-icon {
  position: relative;
  width: 54rpx;
  height: 42rpx;
  overflow: hidden;
  border: 4rpx solid rgba(181, 153, 138, 0.56);
  border-radius: 12rpx;
  background: linear-gradient(180deg, rgba(255, 163, 73, 0.14), rgba(251, 84, 79, 0.08));
}

.wy-image-error-sun {
  position: absolute;
  top: 8rpx;
  right: 9rpx;
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: rgba(255, 163, 73, 0.86);
}

.wy-image-error-mountain {
  position: absolute;
  left: 8rpx;
  right: 8rpx;
  bottom: -6rpx;
  height: 26rpx;
  border-radius: 8rpx 8rpx 0 0;
  background: linear-gradient(135deg, rgba(181, 153, 138, 0.72) 0 50%, rgba(251, 84, 79, 0.34) 50% 100%);
  transform: rotate(45deg);
}

.wy-image-state-text {
  max-width: 100%;
  color: #977f72;
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1.25;
}

@keyframes wy-image-spin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes wy-image-shimmer {
  0% {
    transform: translateX(-120%);
  }

  60%,
  100% {
    transform: translateX(120%);
  }
}
</style>
