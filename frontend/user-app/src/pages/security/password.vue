<template>
  <AuthShell :title="title" @close="closePage">
    <view class="auth-input-card readonly-card">
      <view class="readonly-label">当前手机号</view>
      <view class="readonly-value">{{ mobile || '当前账号未绑定手机号' }}</view>
    </view>

    <view v-if="!skipSmsVerification" class="auth-input-card">
      <view class="auth-code-row">
        <input v-model.trim="code" class="auth-input" type="number" maxlength="6" placeholder="验证码" />
        <button class="auth-code-btn" :disabled="sending || cooldown > 0 || !mobile" @tap="handleSendCode">
          {{ cooldown > 0 ? `${cooldown}s` : sending ? '发送中' : '获取验证码' }}
        </button>
      </view>
    </view>

    <view v-if="isUpdateMode" class="auth-input-card">
      <input v-model="oldPassword" class="auth-input" password maxlength="64" placeholder="旧密码" />
    </view>

    <view class="auth-input-card">
      <input v-model="newPassword" class="auth-input" password maxlength="64" :placeholder="isUpdateMode ? '新密码' : '请设置密码'" />
    </view>

    <view class="auth-helper security-helper">
      {{ helperText }}
    </view>
    <view v-if="errorMsg" class="error-text">{{ errorMsg }}</view>

    <button class="auth-primary" :disabled="!canContinue || submitting || !mobile" @tap="handleSubmit">
      {{ submitting ? '提交中' : isUpdateMode ? '更新密码' : '设置密码' }}
    </button>

    <view class="auth-separator">or</view>

    <view class="auth-alt-list">
      <AuthOptionButton label="返回我的账户" @tap="closePage">
        <template #icon>
          <IconPassword />
        </template>
      </AuthOptionButton>
    </view>
  </AuthShell>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onHide, onShow, onUnload } from '@dcloudio/uni-app'
import { changePassword, sendSmsCode } from '@/api/auth'
import { ApiError } from '@/api/http'
import IconPassword from '@/components/icons/IconPassword.vue'
import AuthShell from '@/components/ui/AuthShell.vue'
import AuthOptionButton from '@/components/ui/AuthOptionButton.vue'
import { LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY } from '@/constants/storage'
import { useAuthStore } from '@/stores/auth'
import { requireCode, requirePassword } from '@/utils/validators'

const MOBILE_LOGIN_SMS_BYPASS_MS = 60 * 1000

const authStore = useAuthStore()
const code = ref('')
const oldPassword = ref('')
const newPassword = ref('')
const errorMsg = ref('')
const sending = ref(false)
const submitting = ref(false)
const cooldown = ref(0)
const nowMs = ref(Date.now())
const mobile = computed(() => authStore.profile?.mobile || '')
const loginMethod = computed(() => String(uni.getStorageSync(LAST_LOGIN_METHOD_KEY) || ''))
const lastLoginAtMs = computed(() => {
  const raw = String(uni.getStorageSync(LAST_LOGIN_AT_KEY) || '')
  const parsed = Number(raw)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : 0
})
const skipSmsVerification = computed(() => (
  loginMethod.value === 'MOBILE_CODE'
  && lastLoginAtMs.value > 0
  && nowMs.value - lastLoginAtMs.value <= MOBILE_LOGIN_SMS_BYPASS_MS
))
const isUpdateMode = computed(() => Boolean(authStore.profile?.hasPassword) && loginMethod.value !== 'MOBILE_CODE')
const title = computed(() => isUpdateMode.value ? '更新密码' : '设置密码')
const helperText = computed(() => {
  if (skipSmsVerification.value) {
    const remainSeconds = Math.max(0, Math.ceil((MOBILE_LOGIN_SMS_BYPASS_MS - (nowMs.value - lastLoginAtMs.value)) / 1000))
    return `当前登录已完成短信验证，${remainSeconds} 秒内可直接设置新密码，密码至少 6 位。`
  }
  return isUpdateMode.value
    ? '提交前会校验短信验证码和旧密码，新密码至少 6 位。'
    : '提交前需要先完成短信验证码校验，密码至少 6 位。'
})
const canContinue = computed(() => {
  if (!mobile.value || !newPassword.value) {
    return false
  }
  if (!skipSmsVerification.value && !code.value) {
    return false
  }
  return isUpdateMode.value ? Boolean(oldPassword.value) : true
})

onShow(async () => {
  if (!authStore.isLoggedIn) {
    goLogin()
    return
  }
  if (!authStore.profile) {
    try {
      await authStore.refreshProfile()
    } catch {
      goLogin()
    }
  }
  startBypassTimer()
})

onHide(() => {
  stopBypassTimer()
})

onUnload(() => {
  stopBypassTimer()
})

function startCooldown(seconds: number) {
  cooldown.value = seconds
  const timer = setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0) {
      clearInterval(timer)
    }
  }, 1000)
}

async function handleSendCode() {
  errorMsg.value = ''
  if (!mobile.value) {
    errorMsg.value = '当前账号未绑定手机号，暂时无法设置密码'
    return
  }
  sending.value = true
  try {
    const result = await sendSmsCode(mobile.value, 'change-password')
    startCooldown(result.cooldownSeconds)
    uni.showToast({ title: result.devCode ? `验证码 ${result.devCode}` : '验证码已发送', icon: 'none' })
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '验证码发送失败'
  } finally {
    sending.value = false
  }
}

async function handleSubmit() {
  errorMsg.value = ''
  if (!mobile.value) {
    errorMsg.value = '当前账号未绑定手机号，暂时无法设置密码'
    return
  }
  if (isUpdateMode.value && !oldPassword.value) {
    errorMsg.value = '请输入旧密码'
    return
  }
  errorMsg.value = (!skipSmsVerification.value ? requireCode(code.value) : '')
    || (isUpdateMode.value ? requirePassword(oldPassword.value) : '')
    || requirePassword(newPassword.value)
  if (errorMsg.value) {
    return
  }
  submitting.value = true
  try {
    await changePassword(mobile.value, code.value, newPassword.value, isUpdateMode.value ? oldPassword.value : undefined)
    uni.setStorageSync(LAST_LOGIN_METHOD_KEY, 'PASSWORD')
    uni.removeStorageSync(LAST_LOGIN_AT_KEY)
    uni.showToast({ title: isUpdateMode.value ? '密码已更新' : '密码已设置', icon: 'success' })
    setTimeout(() => {
      closePage()
    }, 350)
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : (isUpdateMode.value ? '密码更新失败' : '密码设置失败')
  } finally {
    submitting.value = false
  }
}

function closePage() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
    return
  }
  uni.reLaunch({ url: '/pages/mine/index' })
}

function goLogin() {
  uni.reLaunch({ url: '/pages/login/index' })
}

let bypassTimer: ReturnType<typeof setInterval> | null = null

function startBypassTimer() {
  stopBypassTimer()
  nowMs.value = Date.now()
  bypassTimer = setInterval(() => {
    nowMs.value = Date.now()
  }, 1000)
}

function stopBypassTimer() {
  if (bypassTimer) {
    clearInterval(bypassTimer)
    bypassTimer = null
  }
}
</script>

<style scoped lang="scss">
.readonly-card {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 10rpx;
  min-height: 116rpx;
  padding: 18rpx 32rpx 16rpx;
}

.readonly-label {
  color: var(--wy-muted);
  font-size: 24rpx;
  line-height: 1.2;
}

.readonly-value {
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 600;
  line-height: 1.2;
}

.security-helper {
  margin-bottom: 16rpx;
}
</style>
