<template>
  <view class="primary-topbar" :style="topbarStyle">
    <view
      class="brand-block"
      :class="{ 'brand-block--interactive': homeEnabled }"
      @tap="handleHome"
    >
      <view class="brand-mark">
        <view class="brand-mark__cap" />
      </view>
      <view class="brand-copy">
        <text class="brand-kicker">YUE CLASS</text>
        <text class="brand-title">万岳课堂</text>
      </view>
    </view>

    <view class="search-bar">
      <view class="search-icon">
        <view class="search-icon__ring" />
      </view>
      <input
        :value="modelValue"
        class="search-input"
        confirm-type="search"
        :placeholder="placeholder"
        @input="handleInput"
        @confirm="handleSearch"
      />
    </view>

    <button class="cart-btn" hover-class="cart-btn--active" @tap="$emit('cart')">
      <view class="cart-btn__core">
        <view class="cart-icon">
          <view class="cart-icon__handle" />
          <view class="cart-icon__body" />
          <view class="cart-icon__tag" />
        </view>
      </view>
      <view v-if="cartCount > 0" class="cart-badge">{{ cartBadgeText }}</view>
    </button>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { getStatusBarHeight } from '@/utils/layout'

const props = withDefaults(defineProps<{
  modelValue: string
  placeholder?: string
  cartCount?: number
  homeEnabled?: boolean
}>(), {
  placeholder: '搜索课程, 老师',
  cartCount: 0,
  homeEnabled: false,
})

const emit = defineEmits<{
  (event: 'update:modelValue', value: string): void
  (event: 'search'): void
  (event: 'cart'): void
  (event: 'home'): void
}>()

const topbarStyle = computed(() => ({
  '--wy-safe-top': `${getStatusBarHeight()}px`,
}))

const cartBadgeText = computed(() => (props.cartCount > 99 ? '99+' : String(props.cartCount || 0)))

function handleInput(event: any) {
  emit('update:modelValue', event.detail?.value || '')
}

function handleSearch() {
  emit('search')
}

function handleHome() {
  if (!props.homeEnabled) {
    return
  }
  emit('home')
}
</script>

<style scoped lang="scss">
.primary-topbar {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) 96rpx;
  gap: 16rpx;
  align-items: center;
  padding-top: calc(var(--wy-safe-top, 0px) + 10rpx);
}

.brand-block {
  display: flex;
  align-items: center;
  gap: 14rpx;
  transition: transform 160ms ease, opacity 160ms ease;
}

.brand-block--interactive:active {
  opacity: 0.86;
  transform: scale(0.98);
}

.brand-mark {
  position: relative;
  display: flex;
  width: 72rpx;
  height: 72rpx;
  align-items: center;
  justify-content: center;
  border-radius: 24rpx;
  background: linear-gradient(145deg, #ff7b5f, var(--wy-accent));
  box-shadow: 0 14rpx 28rpx rgba(251, 84, 79, 0.24);
}

.brand-mark__cap {
  position: relative;
  width: 32rpx;
  height: 18rpx;
  border-radius: 4rpx 4rpx 8rpx 8rpx;
  background: #fff8f0;
}

.brand-mark__cap::before,
.brand-mark__cap::after {
  content: '';
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
}

.brand-mark__cap::before {
  top: -12rpx;
  width: 0;
  height: 0;
  border-left: 20rpx solid transparent;
  border-right: 20rpx solid transparent;
  border-bottom: 12rpx solid #fff8f0;
}

.brand-mark__cap::after {
  right: -10rpx;
  top: 4rpx;
  left: auto;
  width: 2rpx;
  height: 18rpx;
  transform: none;
  background: #fff8f0;
  box-shadow: 6rpx 4rpx 0 0 #fff8f0;
}

.brand-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4rpx;
}

.brand-kicker {
  color: rgba(123, 109, 101, 0.76);
  font-size: 18rpx;
  font-weight: 700;
  letter-spacing: 2rpx;
}

.brand-title {
  color: var(--wy-ink);
  font-size: 30rpx;
  font-weight: 900;
  letter-spacing: -1rpx;
  white-space: nowrap;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 12rpx;
  min-width: 0;
  height: 76rpx;
  padding: 0 22rpx;
  border: 1rpx solid rgba(119, 69, 41, 0.08);
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 12rpx 32rpx rgba(183, 96, 61, 0.08);
}

.search-icon {
  position: relative;
  width: 30rpx;
  height: 30rpx;
}

.search-icon__ring {
  position: absolute;
  left: 0;
  top: 0;
  width: 20rpx;
  height: 20rpx;
  border: 3rpx solid #c5b2a8;
  border-radius: 50%;
}

.search-icon__ring::after {
  content: '';
  position: absolute;
  right: -10rpx;
  bottom: -8rpx;
  width: 12rpx;
  height: 3rpx;
  border-radius: 999rpx;
  background: #c5b2a8;
  transform: rotate(42deg);
}

.search-input {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  color: var(--wy-ink);
  font-size: 25rpx;
}

.cart-btn {
  position: relative;
  display: flex;
  width: 96rpx;
  min-width: 96rpx;
  height: 78rpx;
  min-height: 78rpx;
  padding: 0;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border: 1.5rpx solid rgba(251, 84, 79, 0.12);
  border-radius: 30rpx;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98) 0%, rgba(255, 244, 239, 0.98) 100%);
  box-shadow: 0 14rpx 30rpx rgba(183, 96, 61, 0.12);
}

.cart-btn::after {
  content: '';
  position: absolute;
}

.cart-btn::after {
  right: -12rpx;
  bottom: -16rpx;
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(251, 84, 79, 0.22) 0%, rgba(251, 84, 79, 0) 72%);
}

.cart-btn__core {
  position: relative;
  z-index: 1;
  display: flex;
  width: 100%;
  height: 100%;
  align-items: center;
  justify-content: center;
}

.cart-icon {
  position: relative;
  width: 34rpx;
  height: 36rpx;
}

.cart-icon__handle {
  position: absolute;
  left: 9rpx;
  top: 2rpx;
  width: 16rpx;
  height: 10rpx;
  border: 3rpx solid rgba(245, 86, 79, 0.88);
  border-bottom: 0;
  border-radius: 999rpx 999rpx 0 0;
}

.cart-icon__body {
  position: absolute;
  left: 5rpx;
  top: 11rpx;
  width: 24rpx;
  height: 22rpx;
  border: 3rpx solid rgba(245, 86, 79, 0.92);
  border-radius: 8rpx 8rpx 10rpx 10rpx;
  background: linear-gradient(180deg, #fffaf7 0%, #ffe8de 100%);
  box-shadow: 0 6rpx 12rpx rgba(251, 84, 79, 0.14);
}

.cart-icon__body::before,
.cart-icon__body::after {
  content: '';
  position: absolute;
  top: -7rpx;
  width: 3rpx;
  height: 7rpx;
  border-radius: 999rpx;
  background: rgba(245, 86, 79, 0.92);
}

.cart-icon__body::before {
  left: 4rpx;
}

.cart-icon__body::after {
  right: 4rpx;
}

.cart-icon__tag {
  position: absolute;
  right: 2rpx;
  top: 14rpx;
  width: 8rpx;
  height: 10rpx;
  border-radius: 4rpx 4rpx 6rpx 6rpx;
  background: linear-gradient(180deg, #ffcf87 0%, #ffb14d 100%);
  box-shadow: 0 4rpx 8rpx rgba(255, 163, 73, 0.2);
  transform: rotate(18deg);
}

.cart-icon__tag::after {
  content: '';
  position: absolute;
  left: 50%;
  top: 2rpx;
  width: 2rpx;
  height: 2rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.95);
  transform: translateX(-50%);
}

.cart-badge {
  position: absolute;
  top: -4rpx;
  right: -2rpx;
  display: flex;
  min-width: 34rpx;
  height: 34rpx;
  align-items: center;
  justify-content: center;
  padding: 0 8rpx;
  border: 4rpx solid #fff7f3;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff9565 0%, var(--wy-accent) 68%, var(--wy-accent-strong) 100%);
  color: #fff;
  font-size: 18rpx;
  line-height: 1;
  font-weight: 700;
  text-align: center;
  box-shadow: 0 10rpx 20rpx rgba(251, 84, 79, 0.22);
}

.cart-btn--active {
  transform: scale(0.97);
  box-shadow: 0 10rpx 22rpx rgba(183, 96, 61, 0.1);
}
</style>
