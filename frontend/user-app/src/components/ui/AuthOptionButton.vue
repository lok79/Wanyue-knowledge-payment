<template>
  <button class="auth-alt-btn" :disabled="disabled" @tap="emit('tap')">
    <view v-if="$slots.icon" class="auth-alt-icon">
      <slot name="icon" />
    </view>
    <text class="auth-alt-label">{{ label }}</text>
  </button>
</template>

<script setup lang="ts">
withDefaults(defineProps<{
  label: string
  disabled?: boolean
}>(), {
  disabled: false,
})

const emit = defineEmits<{
  (event: 'tap'): void
}>()
</script>
