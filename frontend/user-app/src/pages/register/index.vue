<template>
  <AuthShell title="注册" @close="goLogin">
    <view class="auth-input-card">
      <input v-model.trim="mobile" class="auth-input" type="number" maxlength="11" placeholder="手机号" />
    </view>

    <view class="auth-input-card">
      <view class="auth-code-row">
        <input v-model.trim="code" class="auth-input" type="number" maxlength="6" placeholder="验证码" />
        <button class="auth-code-btn" :disabled="sending || cooldown > 0" @tap="handleSendCode">
          {{ cooldown > 0 ? `${cooldown}s` : sending ? '发送中' : '获取验证码' }}
        </button>
      </view>
    </view>

    <view class="auth-input-card">
      <input v-model="password" class="auth-input" password maxlength="64" placeholder="设置密码" />
    </view>

    <view v-if="errorMsg" class="error-text">{{ errorMsg }}</view>
    <button class="auth-primary" :disabled="!canContinue || submitting" @tap="handleRegister">
      {{ submitting ? 'Creating...' : 'Continue' }}
    </button>

    <view class="auth-separator">or</view>

    <view class="auth-alt-list">
      <AuthOptionButton label="Log in with Phone" @tap="goLogin">
        <template #icon>
          <IconPhone />
        </template>
      </AuthOptionButton>
    </view>

    <view class="auth-helper">验证码通过后会自动创建账号并进入个人中心。</view>
  </AuthShell>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { registerByMobile, sendSmsCode } from '@/api/auth'
import { ApiError } from '@/api/http'
import IconPhone from '@/components/icons/IconPhone.vue'
import AuthShell from '@/components/ui/AuthShell.vue'
import AuthOptionButton from '@/components/ui/AuthOptionButton.vue'
import { LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY, LAST_LOGIN_MOBILE_KEY } from '@/constants/storage'
import { useAuthStore } from '@/stores/auth'
import { requireCode, requireMobile, requirePassword } from '@/utils/validators'

const authStore = useAuthStore()
const mobile = ref('')
const code = ref('')
const password = ref('')
const errorMsg = ref('')
const sending = ref(false)
const submitting = ref(false)
const cooldown = ref(0)
const canContinue = computed(() => /^1\d{10}$/.test(mobile.value) && Boolean(code.value) && Boolean(password.value))

function startCooldown(seconds: number) {
  cooldown.value = seconds
  const timer = setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0) clearInterval(timer)
  }, 1000)
}

async function handleSendCode() {
  errorMsg.value = requireMobile(mobile.value)
  if (errorMsg.value) return
  sending.value = true
  try {
    const result = await sendSmsCode(mobile.value, 'register')
    startCooldown(result.cooldownSeconds)
    uni.showToast({ title: result.devCode ? `验证码 ${result.devCode}` : '验证码已发送', icon: 'none' })
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '验证码发送失败'
  } finally {
    sending.value = false
  }
}

async function handleRegister() {
  errorMsg.value = requireMobile(mobile.value) || requireCode(code.value) || requirePassword(password.value)
  if (errorMsg.value) return
  submitting.value = true
  try {
    const tokens = await registerByMobile(mobile.value, code.value, password.value)
    uni.setStorageSync(LAST_LOGIN_MOBILE_KEY, mobile.value)
    uni.setStorageSync(LAST_LOGIN_METHOD_KEY, 'PASSWORD')
    uni.removeStorageSync(LAST_LOGIN_AT_KEY)
    authStore.setTokens(tokens)
    await authStore.refreshProfile()
    uni.reLaunch({ url: '/pages/mine/index' })
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '注册失败'
  } finally {
    submitting.value = false
  }
}

function goLogin() {
  uni.redirectTo({ url: '/pages/login/index' })
}
</script>
