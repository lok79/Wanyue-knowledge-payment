<template>
  <view class="page-hero fade-up">
    <view class="page-hero-title">{{ title }}</view>
    <view v-if="subtitle" class="page-hero-subtitle">{{ subtitle }}</view>
  </view>
</template>

<script setup lang="ts">
defineProps<{
  title: string
  subtitle?: string
}>()
</script>
