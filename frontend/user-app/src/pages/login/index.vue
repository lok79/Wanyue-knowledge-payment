<template>
  <AuthShell title="登录或注册" @close="handleTopClose">
    <view class="auth-input-card">
      <input v-model.trim="mobile" class="auth-input" type="number" maxlength="11" placeholder="手机号" />
    </view>

    <view v-if="mode === 'mobile'" class="auth-input-card">
      <view class="auth-code-row">
        <input v-model.trim="code" class="auth-input" type="number" maxlength="6" placeholder="验证码" />
        <button class="auth-code-btn" :disabled="sending || cooldown > 0" @tap="handleSendCode">
          {{ cooldown > 0 ? `${cooldown}s` : sending ? '发送中' : '获取验证码' }}
        </button>
      </view>
    </view>

    <view v-else class="auth-input-card">
      <input v-model="password" class="auth-input" password maxlength="64" placeholder="密码" />
    </view>

    <view v-if="errorMsg" class="error-text">{{ errorMsg }}</view>
    <button class="auth-primary" :disabled="!canContinue || submitting" @tap="handleLogin">
      {{ submitting ? '继续中' : 'Continue' }}
    </button>

    <view class="auth-separator">or</view>

    <view class="auth-alt-list">
      <AuthOptionButton :label="mode === 'mobile' ? 'Continue with Password' : 'Continue with Phone'" @tap="toggleMode">
        <template #icon>
          <IconPassword v-if="mode === 'mobile'" />
          <IconPhone v-else />
        </template>
      </AuthOptionButton>

      <AuthOptionButton :label="wechatLoading ? 'Opening WeChat' : 'Continue with WeChat'" :disabled="wechatLoading" @tap="handleWechatLogin">
        <template #icon>
          <IconWechat />
        </template>
      </AuthOptionButton>

      <AuthOptionButton label="Sign up with Phone" @tap="goRegister">
        <template #icon>
          <IconPlus />
        </template>
      </AuthOptionButton>

      <AuthOptionButton label="Reset Password" @tap="goForgot">
        <template #icon>
          <IconQuestion />
        </template>
      </AuthOptionButton>
    </view>

    <view class="auth-helper">继续即表示你同意使用手机号完成身份验证。</view>
  </AuthShell>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getWechatH5AuthorizeUrl, loginByMobile, loginByPassword, sendSmsCode, wechatH5Callback } from '@/api/auth'
import { ApiError } from '@/api/http'
import IconPassword from '@/components/icons/IconPassword.vue'
import IconPhone from '@/components/icons/IconPhone.vue'
import IconWechat from '@/components/icons/IconWechat.vue'
import IconPlus from '@/components/icons/IconPlus.vue'
import IconQuestion from '@/components/icons/IconQuestion.vue'
import AuthShell from '@/components/ui/AuthShell.vue'
import AuthOptionButton from '@/components/ui/AuthOptionButton.vue'
import { LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY, LAST_LOGIN_MOBILE_KEY } from '@/constants/storage'
import { useAuthStore } from '@/stores/auth'
import type { Profile, TokenResponse } from '@/types/api'
import { buildOnboardingUrl, needsProfileOnboarding } from '@/utils/onboarding'
import { requireCode, requireMobile, requirePassword } from '@/utils/validators'

const authStore = useAuthStore()
const mode = ref<'mobile' | 'password'>('mobile')
const mobile = ref('')
const code = ref('')
const password = ref('')
const errorMsg = ref('')
const sending = ref(false)
const submitting = ref(false)
const wechatLoading = ref(false)
const cooldown = ref(0)
const canContinue = computed(() => {
  if (!/^1\d{10}$/.test(mobile.value)) {
    return false
  }
  return mode.value === 'mobile' ? Boolean(code.value) : Boolean(password.value)
})

onLoad(async (query) => {
  restoreLastLoginMobile()
  if (authStore.isLoggedIn && typeof query?.code !== 'string') {
    try {
      const profile = await authStore.refreshProfile()
      redirectAfterLogin(profile, '/pages/mine/index')
      return
    } catch (error) {
      if (authStore.isLoggedIn) {
        errorMsg.value = error instanceof ApiError ? error.message : '登录状态已失效，请重新登录'
      }
    }
  }
  if (typeof query?.code === 'string') {
    await finishWechatLogin(() => wechatH5Callback(query.code as string))
  }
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
  errorMsg.value = requireMobile(mobile.value)
  if (errorMsg.value) {
    return
  }
  sending.value = true
  try {
    const result = await sendSmsCode(mobile.value, 'login')
    startCooldown(result.cooldownSeconds)
    uni.showToast({ title: result.devCode ? `验证码 ${result.devCode}` : '验证码已发送', icon: 'none' })
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '验证码发送失败'
  } finally {
    sending.value = false
  }
}

async function handleLogin() {
  errorMsg.value = requireMobile(mobile.value)
  if (!errorMsg.value && mode.value === 'mobile') {
    errorMsg.value = requireCode(code.value)
  }
  if (!errorMsg.value && mode.value === 'password') {
    errorMsg.value = requirePassword(password.value)
  }
  if (errorMsg.value) {
    return
  }

  submitting.value = true
  try {
    const tokens = mode.value === 'mobile'
      ? await loginByMobile(mobile.value, code.value)
      : await loginByPassword(mobile.value, password.value)
    rememberLoginState(mode.value === 'mobile' ? 'MOBILE_CODE' : 'PASSWORD')
    authStore.setTokens(tokens)
    const profile = await authStore.refreshProfile()
    redirectAfterLogin(profile, '/pages/mine/index')
  } catch (error) {
    errorMsg.value = error instanceof ApiError ? error.message : '登录失败'
  } finally {
    submitting.value = false
  }
}

async function handleWechatLogin() {
  if (wechatLoading.value) {
    return
  }
  await finishWechatLogin(async () => {
    const redirectUri = globalThis.location?.href || 'http://localhost:5173/#/pages/login/index'
    const response = await getWechatH5AuthorizeUrl(redirectUri)
    if (response.authorizeUrl.includes('mock-h5-code')) {
      return wechatH5Callback('mock-h5-code')
    }
    globalThis.location.href = response.authorizeUrl
    return new Promise(() => undefined)
  })
}

async function finishWechatLogin(loginAction: () => Promise<TokenResponse>) {
  errorMsg.value = ''
  wechatLoading.value = true
  try {
    const tokens = await loginAction()
    rememberLoginState('WECHAT')
    authStore.setTokens(tokens)
    const profile = await authStore.refreshProfile()
    redirectAfterWechatLogin(profile)
  } catch (error) {
    if (error instanceof ApiError) {
      errorMsg.value = error.message
    } else if (error instanceof Error && error.message) {
      errorMsg.value = error.message
    } else {
      errorMsg.value = '微信登录失败'
    }
  } finally {
    wechatLoading.value = false
  }
}

function redirectAfterWechatLogin(profile: Profile | null) {
  redirectAfterLogin(profile, '/pages/mine/index')
}

function redirectAfterLogin(profile: Profile | null, fallbackUrl: string) {
  if (needsProfileOnboarding(profile)) {
    uni.reLaunch({ url: buildOnboardingUrl(fallbackUrl) })
    return
  }
  uni.reLaunch({ url: fallbackUrl })
}

function goRegister() {
  uni.navigateTo({ url: '/pages/register/index' })
}

function goForgot() {
  uni.navigateTo({ url: '/pages/forgot/index' })
}

function toggleMode() {
  mode.value = mode.value === 'mobile' ? 'password' : 'mobile'
  errorMsg.value = ''
}

function restoreLastLoginMobile() {
  const cachedMobile = uni.getStorageSync(LAST_LOGIN_MOBILE_KEY)
  if (typeof cachedMobile === 'string' && /^1\d{10}$/.test(cachedMobile)) {
    mobile.value = cachedMobile
  }
}

function rememberLoginState(loginMethod: 'MOBILE_CODE' | 'PASSWORD' | 'WECHAT') {
  uni.setStorageSync(LAST_LOGIN_MOBILE_KEY, mobile.value)
  uni.setStorageSync(LAST_LOGIN_METHOD_KEY, loginMethod)
  if (loginMethod === 'MOBILE_CODE') {
    uni.setStorageSync(LAST_LOGIN_AT_KEY, String(Date.now()))
    return
  }
  uni.removeStorageSync(LAST_LOGIN_AT_KEY)
}

function handleTopClose() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
    return
  }
  uni.reLaunch({ url: '/pages/course/home' })
}
</script>
