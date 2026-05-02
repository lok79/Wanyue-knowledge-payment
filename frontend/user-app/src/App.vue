<template>
  <slot />
</template>

<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'
import { onHide, onShow } from '@dcloudio/uni-app'
import { useAuthStore } from '@/stores/auth'
import { getMessageList } from '@/api/interaction'
import type { MessageItem } from '@/types/api'
import { LEARNING_REMINDER_LAST_POPUP_ID_KEY } from '@/constants/storage'
import { SESSION_CLEARED_EVENT } from '@/utils/session'

const authStore = useAuthStore()
const REMINDER_POLL_INTERVAL_MS = 30 * 1000
let reminderTimer: ReturnType<typeof setInterval> | null = null
let polling = false

function handleSessionCleared() {
  authStore.clearSession()
}

function startReminderPolling() {
  stopReminderPolling()
  void checkAndPopupLearningReminder()
  reminderTimer = setInterval(() => {
    void checkAndPopupLearningReminder()
  }, REMINDER_POLL_INTERVAL_MS)
}

function stopReminderPolling() {
  if (!reminderTimer) {
    return
  }
  clearInterval(reminderTimer)
  reminderTimer = null
}

async function checkAndPopupLearningReminder() {
  if (polling || !authStore.isLoggedIn) {
    return
  }
  polling = true
  try {
    const response = await getMessageList({ page: 1, pageSize: 20 })
    const target = pickLatestLearningReminder(response.list)
    if (!target) {
      return
    }
    const lastPopupId = Number(uni.getStorageSync(LEARNING_REMINDER_LAST_POPUP_ID_KEY) || 0)
    if (target.id <= lastPopupId) {
      return
    }
    uni.setStorageSync(LEARNING_REMINDER_LAST_POPUP_ID_KEY, String(target.id))
    uni.showModal({
      title: target.title || '学习提醒',
      content: target.content,
      confirmText: '去学习',
      cancelText: '稍后',
      success: (result) => {
        if (!result.confirm) {
          return
        }
        uni.navigateTo({ url: '/pages/learn/plan' })
      },
    })
  } catch {
    // keep silent for global polling
  } finally {
    polling = false
  }
}

function pickLatestLearningReminder(list: MessageItem[]) {
  return list.find((item) => item.bizType === 'system' && item.title === '学习提醒' && !item.read) || null
}

onMounted(() => {
  uni.$on(SESSION_CLEARED_EVENT, handleSessionCleared)
})

onUnmounted(() => {
  uni.$off(SESSION_CLEARED_EVENT, handleSessionCleared)
  stopReminderPolling()
})

onShow(() => {
  startReminderPolling()
})

onHide(() => {
  stopReminderPolling()
})
</script>

<style lang="scss">
@use './styles/app.scss';
</style>
