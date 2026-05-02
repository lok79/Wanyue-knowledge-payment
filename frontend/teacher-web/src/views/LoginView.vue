<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Lock, Message, UserFilled } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { useRuntimeStore } from '../stores/runtime'
import { useWorkspaceStore } from '../stores/workspace'

const LAST_LOGIN_MOBILE_KEY = 'wanyue_teacher_last_login_mobile'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const runtimeStore = useRuntimeStore()
const workspaceStore = useWorkspaceStore()

const activeTab = ref('password')
const loading = ref(false)
const codeLoading = ref(false)
const message = ref(route.query.reason || '')
const form = reactive({
  baseUrl: runtimeStore.baseUrl,
  mobile: loadRememberedMobile(),
  password: '',
  code: '',
})

const redirect = computed(() => String(route.query.redirect || '/dashboard'))

async function sendCode() {
  if (!/^1\d{10}$/.test(form.mobile)) {
    message.value = '请输入正确的手机号。'
    return
  }
  codeLoading.value = true
  try {
    runtimeStore.saveSettings({ baseUrl: form.baseUrl.trim() })
    const result = await authStore.sendLoginCode(form.mobile.trim())
    message.value = result.devCode ? `验证码已发送。开发环境验证码：${result.devCode}` : '验证码已发送，请查收短信。'
  } catch (error) {
    message.value = error.message
  } finally {
    codeLoading.value = false
  }
}

async function submit() {
  if (!/^1\d{10}$/.test(form.mobile)) {
    message.value = '请输入正确的手机号。'
    return
  }
  if (activeTab.value === 'password' && !form.password) {
    message.value = '请输入登录密码。'
    return
  }
  if (activeTab.value === 'sms' && !form.code) {
    message.value = '请输入短信验证码。'
    return
  }
  loading.value = true
  message.value = ''
  try {
    runtimeStore.saveSettings({ baseUrl: form.baseUrl.trim() })
    workspaceStore.resetWorkspace()
    if (activeTab.value === 'password') {
      await authStore.loginByPassword({ mobile: form.mobile.trim(), password: form.password })
    } else {
      await authStore.loginByMobile({ mobile: form.mobile.trim(), code: form.code.trim() })
    }
    rememberMobile(form.mobile.trim())
    workspaceStore.setNotice('success', '讲师登录成功。')
    router.replace(redirect.value)
  } catch (error) {
    message.value = error.message
  } finally {
    loading.value = false
  }
}

function loadRememberedMobile() {
  try {
    const cachedMobile = localStorage.getItem(LAST_LOGIN_MOBILE_KEY) || ''
    return /^1\d{10}$/.test(cachedMobile) ? cachedMobile : ''
  } catch {
    return ''
  }
}

function rememberMobile(mobile) {
  try {
    localStorage.setItem(LAST_LOGIN_MOBILE_KEY, mobile)
  } catch {
    // Ignore storage failures and keep login flow available.
  }
}
</script>

<template>
  <main class="login-shell login-shell--teacher">
    <section class="login-hero">
      <div class="login-hero__badge">Wanyue Teacher</div>
      <h1>讲师后台登录</h1>
      <p>登录后自动校验 TEACHER 角色和讲师认证状态，未通过认证的账号不能进入教师工作台。</p>
      <div class="login-hero__grid">
        <span>JWT 登录态</span>
        <span>讲师认证</span>
        <span>课程管理</span>
        <span>收益统计</span>
      </div>
    </section>

    <section class="login-panel wy-card">
      <h2>讲师登录</h2>
      <p class="login-panel__desc"></p>

      <el-alert v-if="message" :title="message" type="warning" show-icon :closable="false" />

      <el-form label-position="top" @submit.prevent="submit">
        <!-- <el-form-item label="网关地址">
          <el-input v-model="form.baseUrl" placeholder="http://localhost:8080" />
        </el-form-item> -->
        <el-form-item label="手机号">
          <el-input v-model="form.mobile" maxlength="11" placeholder="讲师手机号" :prefix-icon="UserFilled" />
        </el-form-item>

        <el-tabs v-model="activeTab" stretch>
          <el-tab-pane label="密码登录" name="password">
            <el-form-item label="密码">
              <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" :prefix-icon="Lock" @keyup.enter="submit" />
            </el-form-item>
          </el-tab-pane>
          <el-tab-pane label="短信登录" name="sms">
            <el-form-item label="验证码">
              <div class="login-code-row">
                <el-input v-model="form.code" placeholder="短信验证码" :prefix-icon="Message" @keyup.enter="submit" />
                <el-button :loading="codeLoading" @click="sendCode">获取验证码</el-button>
              </div>
            </el-form-item>
          </el-tab-pane>
        </el-tabs>

        <el-button class="login-submit" type="primary" :loading="loading" @click="submit">登录教师端</el-button>
      </el-form>
    </section>
  </main>
</template>
