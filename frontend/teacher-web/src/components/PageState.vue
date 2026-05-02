<script setup>
defineProps({
  mode: { type: String, default: 'empty' },
  text: { type: String, default: '' },
})
</script>

<template>
  <el-alert
    :title="text"
    :type="mode === 'error' ? 'error' : mode === 'loading' ? 'warning' : mode === 'normal' ? 'success' : 'info'"
    :closable="false"
    show-icon
  />
</template>
