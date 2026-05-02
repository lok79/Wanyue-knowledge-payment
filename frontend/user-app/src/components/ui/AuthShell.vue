<template>
  <view class="auth-page" :style="safeTopStyle">
    <view class="auth-surface">
      <view class="auth-topbar">
        <view class="auth-top-action" @tap="emit('close')">
          <IconClose />
        </view>
        <text class="auth-top-title">{{ title }}</text>
      </view>

      <view class="auth-body fade-up">
        <slot />
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import IconClose from '@/components/icons/IconClose.vue'
import { getStatusBarHeight } from '@/utils/layout'

defineProps<{
  title: string
}>()

const emit = defineEmits<{
  (event: 'close'): void
}>()

const safeTopStyle = computed(() => ({
  '--wy-safe-top': `${getStatusBarHeight()}px`,
}))
</script>
