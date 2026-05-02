<template>
  <view :class="['state-panel', toneClass]">
    <view class="state-panel-title">{{ title }}</view>
    <view class="state-panel-desc">{{ description }}</view>
    <view v-if="$slots.actions" class="state-panel-actions">
      <slot name="actions" />
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(defineProps<{
  title: string
  description: string
  tone?: 'loading' | 'empty' | 'error'
}>(), {
  tone: 'loading',
})

const toneClass = computed(() => `state-panel--${props.tone}`)
</script>

<style scoped lang="scss">
.state-panel {
  position: relative;
  margin-top: 26rpx;
  padding: 40rpx 34rpx;
  overflow: hidden;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background:
    radial-gradient(circle at top right, rgba(255, 163, 73, 0.12), transparent 28%),
    rgba(255, 255, 255, 0.94);
  box-shadow: var(--wy-shadow);
}

.state-panel::before {
  content: '';
  position: absolute;
  left: 0;
  top: 28rpx;
  width: 10rpx;
  height: 58rpx;
  border-radius: 999rpx;
  background: linear-gradient(180deg, var(--wy-secondary), var(--wy-accent));
}

.state-panel--error {
  border-color: rgba(243, 93, 79, 0.16);
  background:
    radial-gradient(circle at top right, rgba(243, 93, 79, 0.1), transparent 28%),
    rgba(255, 247, 245, 0.98);
}

.state-panel--empty::before {
  background: linear-gradient(180deg, #ffc46b, #ffa349);
}

.state-panel--loading::before {
  background: linear-gradient(180deg, #ff8f61, #fb544f);
}

.state-panel-title {
  padding-left: 18rpx;
  font-size: 34rpx;
  font-weight: 800;
  color: var(--wy-ink);
}

.state-panel-desc {
  padding-left: 18rpx;
  margin-top: 12rpx;
  color: var(--wy-muted);
  font-size: 27rpx;
  line-height: 1.6;
}

.state-panel-actions {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  margin-top: 24rpx;
  padding-left: 18rpx;
}
</style>
