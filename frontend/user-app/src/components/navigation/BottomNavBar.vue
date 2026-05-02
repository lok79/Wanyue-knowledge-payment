<template>
  <view class="bottom-nav">
    <view
      v-for="item in navItems"
      :key="item.key"
      class="bottom-nav-item"
      :class="{ active: active === item.key }"
      @tap="navigate(item.key)"
    >
      <view class="bottom-nav-item__shell">
        <view class="nav-icon" :class="`nav-icon--${item.key}`">
          <view class="nav-icon__core" />
        </view>
        <text class="nav-label">{{ item.label }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
type NavKey = 'home' | 'learn' | 'message' | 'mine'

const props = defineProps<{
  active: NavKey
}>()

const navItems: Array<{ key: NavKey; label: string }> = [
  { key: 'home', label: '首页' },
  { key: 'learn', label: '学习' },
  { key: 'message', label: '消息' },
  { key: 'mine', label: '我的' },
]

function navigate(target: NavKey) {
  const targetUrl = urlMap[target]
  if (getCurrentRoute() === normalizeRoute(targetUrl)) {
    uni.vibrateShort?.()
    return
  }
  uni.reLaunch({ url: targetUrl })
}

const urlMap: Record<NavKey, string> = {
  home: '/pages/course/home',
  learn: '/pages/learn/index',
  message: '/pages/message/index',
  mine: '/pages/mine/index',
}

function getCurrentRoute() {
  const pages = getCurrentPages() as Array<{ route?: string }>
  return normalizeRoute(pages[pages.length - 1]?.route)
}

function normalizeRoute(route?: string) {
  if (!route) {
    return ''
  }
  return route.startsWith('/') ? route : `/${route}`
}
</script>

<style scoped lang="scss">
.bottom-nav {
  position: fixed;
  left: 50%;
  bottom: 0;
  z-index: 20;
  display: flex;
  width: min(100%, 750rpx);
  transform: translateX(-50%);
  padding: 12rpx 20rpx calc(16rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid rgba(119, 69, 41, 0.08);
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 -16rpx 40rpx rgba(183, 96, 61, 0.08);
  backdrop-filter: blur(24rpx);
}

.bottom-nav-item {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.bottom-nav-item__shell {
  display: flex;
  min-height: 92rpx;
  min-width: 120rpx;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 10rpx 12rpx;
  border-radius: 999rpx;
  transition: background 180ms ease, transform 180ms ease;
}

.nav-icon {
  position: relative;
  width: 36rpx;
  height: 36rpx;
  color: #bca79b;
}

.nav-icon__core,
.nav-icon::before,
.nav-icon::after {
  position: absolute;
  box-sizing: border-box;
  transition: border-color 180ms ease, background 180ms ease, opacity 180ms ease;
}

.nav-label {
  color: #b29d92;
  font-size: 21rpx;
  font-weight: 700;
}

.nav-icon--home::before {
  content: '';
  left: 50%;
  top: 2rpx;
  width: 0;
  height: 0;
  border-left: 12rpx solid transparent;
  border-right: 12rpx solid transparent;
  border-bottom: 12rpx solid currentColor;
  transform: translateX(-50%);
}

.nav-icon--home .nav-icon__core {
  left: 8rpx;
  bottom: 4rpx;
  width: 20rpx;
  height: 16rpx;
  border: 3rpx solid currentColor;
  border-top: 0;
  border-radius: 0 0 6rpx 6rpx;
}

.nav-icon--learn .nav-icon__core {
  left: 7rpx;
  top: 7rpx;
  width: 22rpx;
  height: 20rpx;
  border: 3rpx solid currentColor;
  border-radius: 6rpx;
}

.nav-icon--learn::before,
.nav-icon--learn::after {
  content: '';
  left: 12rpx;
  width: 12rpx;
  height: 3rpx;
  border-radius: 999rpx;
  background: currentColor;
}

.nav-icon--learn::before {
  top: 13rpx;
}

.nav-icon--learn::after {
  top: 21rpx;
}

.nav-icon--message .nav-icon__core {
  left: 6rpx;
  top: 7rpx;
  width: 24rpx;
  height: 18rpx;
  border: 3rpx solid currentColor;
  border-radius: 10rpx;
}

.nav-icon--message::before {
  content: '';
  left: 10rpx;
  bottom: 6rpx;
  width: 10rpx;
  height: 10rpx;
  border-left: 3rpx solid currentColor;
  border-bottom: 3rpx solid currentColor;
  transform: skew(-24deg) rotate(-12deg);
  border-bottom-left-radius: 2rpx;
}

.nav-icon--mine::before {
  content: '';
  left: 50%;
  top: 4rpx;
  width: 12rpx;
  height: 12rpx;
  border: 3rpx solid currentColor;
  border-radius: 50%;
  transform: translateX(-50%);
}

.nav-icon--mine .nav-icon__core {
  left: 8rpx;
  bottom: 5rpx;
  width: 20rpx;
  height: 12rpx;
  border: 3rpx solid currentColor;
  border-top: 0;
  border-radius: 0 0 14rpx 14rpx;
}

.bottom-nav-item.active .bottom-nav-item__shell {
  background: rgba(251, 84, 79, 0.1);
  transform: translateY(-2rpx);
}

.bottom-nav-item.active .nav-icon,
.bottom-nav-item.active .nav-label {
  color: var(--wy-accent);
}

.bottom-nav-item.active .nav-label {
  text-shadow: 0 6rpx 16rpx rgba(251, 84, 79, 0.14);
}
</style>
