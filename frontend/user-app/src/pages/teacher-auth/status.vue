<template>
  <view class="page-shell">
    <PageHero title="讲师认证状态" subtitle="随时查看审核进度、驳回原因和教师端访问校验结果。" />

    <view v-if="pageState === 'loading'" class="loading-card fade-up">
      <view class="status-title">正在同步认证状态</view>
      <view class="status-desc">请稍候，正在获取最新审核结果。</view>
    </view>

    <view v-else-if="pageState === 'error'" class="error-card fade-up">
      <view class="status-title">状态读取失败</view>
      <view class="status-desc">{{ pageError }}</view>
      <view class="action-stack">
        <button class="secondary-btn" @tap="loadPage">重新加载</button>
      </view>
    </view>

    <view v-else-if="pageState === 'empty'" class="empty-card fade-up">
      <view class="status-title">{{ emptyTitle }}</view>
      <view class="status-desc">{{ emptyDesc }}</view>
      <view class="action-stack">
        <button class="primary-btn" @tap="authStore.isLoggedIn ? goApply() : goLogin()">
          {{ authStore.isLoggedIn ? '去申请' : '去登录' }}
        </button>
      </view>
    </view>

    <view v-else-if="statusInfo" class="fade-up">
      <view class="state-card status-panel">
        <view class="status-chip" :class="statusClass">{{ statusLabel }}</view>
        <view class="state-title">{{ headline }}</view>
        <view class="state-desc">{{ subline }}</view>

        <view class="meta-list">
          <view class="meta-row">
            <text class="meta-label">真实姓名</text>
            <text class="meta-value">{{ statusInfo.realName || '未填写' }}</text>
          </view>
          <view class="meta-row">
            <text class="meta-label">提交时间</text>
            <text class="meta-value">{{ formatTime(statusInfo.submittedAt) }}</text>
          </view>
          <view v-if="statusInfo.auditedAt" class="meta-row">
            <text class="meta-label">审核时间</text>
            <text class="meta-value">{{ formatTime(statusInfo.auditedAt) }}</text>
          </view>
          <view v-if="statusInfo.remark" class="meta-row multi-line">
            <text class="meta-label">审核备注</text>
            <text class="meta-value remark-text">{{ statusInfo.remark }}</text>
          </view>
        </view>
      </view>

      <view class="section-label">讲师简介</view>
      <view class="group-list">
        <view class="intro-block">{{ statusInfo.intro || '暂无简介' }}</view>
      </view>

      <view class="section-label">认证材料</view>
      <view v-if="statusInfo.certFiles.length" class="cert-grid">
        <image
          v-for="(file, index) in statusInfo.certFiles"
          :key="`${file}-${index}`"
          class="cert-image"
          :src="file"
          mode="aspectFill"
          @tap="previewCert(index)"
        />
      </view>
      <view v-else class="empty-card">
        <view class="status-title">暂无材料展示</view>
        <view class="status-desc">当前记录没有可预览的认证材料。</view>
      </view>

      <view v-if="accessInfo" class="section-label">教师端准入校验</view>
      <view v-if="accessInfo" class="group-list">
        <view class="access-row">
          <text class="access-label">访问结果</text>
          <text class="access-value" :class="accessInfo.allowed ? 'ok' : 'fail'">{{ accessInfo.allowed ? '放行' : '拦截' }}</text>
        </view>
        <view class="access-note">{{ accessInfo.message }}</view>
      </view>

      <view class="action-stack">
        <button v-if="statusInfo.status === 3" class="primary-btn" @tap="goApply">重新提交申请</button>
        <button v-if="statusInfo.status !== 3" class="secondary-btn" @tap="loadPage">刷新状态</button>
        <button class="ghost-btn" @tap="goMine">返回个人中心</button>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getTeacherAccessCheck, getTeacherAuthStatus } from '@/api/user'
import PageHero from '@/components/ui/PageHero.vue'
import { useAuthStore } from '@/stores/auth'
import type { TeacherAccessCheck, TeacherAuthStatus } from '@/types/api'

const authStore = useAuthStore()
const pageState = ref<'loading' | 'error' | 'empty' | 'normal'>('loading')
const pageError = ref('')
const emptyTitle = ref('还没有认证记录')
const emptyDesc = ref('你尚未提交讲师认证申请，现在可以直接开始填写资料。')
const statusInfo = ref<TeacherAuthStatus | null>(null)
const accessInfo = ref<TeacherAccessCheck | null>(null)

const statusLabel = computed(() => {
  switch (statusInfo.value?.status) {
    case 1:
      return '审核中'
    case 2:
      return '已通过'
    case 3:
      return '已驳回'
    default:
      return '未申请'
  }
})

const statusClass = computed(() => {
  switch (statusInfo.value?.status) {
    case 2:
      return 'pass'
    case 3:
      return 'reject'
    default:
      return 'pending'
  }
})

const headline = computed(() => {
  switch (statusInfo.value?.status) {
    case 1:
      return '资料已提交，等待后台审核'
    case 2:
      return '认证通过，教师端权限已开通'
    case 3:
      return '资料未通过审核，请按原因补充后重新提交'
    default:
      return '还没有认证记录'
  }
})

const subline = computed(() => {
  switch (statusInfo.value?.status) {
    case 1:
      return '审核期间不可重复提交，建议保持手机号畅通，留意后续审核结果。'
    case 2:
      return '你的账号角色已经联动为教师，可继续进入教师端。'
    case 3:
      return statusInfo.value?.remark || '请完善资料后再次提交。'
    default:
      return '请先提交讲师认证申请。'
  }
})

onShow(() => {
  loadPage()
})

async function loadPage() {
  if (!authStore.isLoggedIn) {
    emptyTitle.value = '请先登录'
    emptyDesc.value = '登录后才能查看讲师认证状态和教师端访问结果。'
    pageState.value = 'empty'
    return
  }
  pageState.value = 'loading'
  pageError.value = ''
  accessInfo.value = null
  try {
    const status = await getTeacherAuthStatus()
    statusInfo.value = status
    if (authStore.profile) {
      authStore.applyProfile({
        ...authStore.profile,
        roleType: status.roleType,
        teacherAuthStatus: status.status,
      })
    }
    if (status.status === 0 && !status.submittedAt) {
      emptyTitle.value = '还没有认证记录'
      emptyDesc.value = '你尚未提交讲师认证申请，现在可以直接开始填写资料。'
      pageState.value = 'empty'
      return
    }
    if (status.status === 2) {
      accessInfo.value = await getTeacherAccessCheck()
    }
    pageState.value = 'normal'
  } catch (error) {
    pageError.value = error instanceof ApiError ? error.message : '认证状态读取失败'
    pageState.value = 'error'
  }
}

function formatTime(value: string | null) {
  if (!value) {
    return '未生成'
  }
  return value.replace('T', ' ').slice(0, 16)
}

function previewCert(index: number) {
  if (!statusInfo.value?.certFiles.length) {
    return
  }
  uni.previewImage({
    current: index,
    urls: statusInfo.value.certFiles,
  })
}

function goApply() {
  uni.navigateTo({ url: '/pages/teacher-auth/apply' })
}

function goMine() {
  uni.reLaunch({ url: '/pages/mine/index' })
}

function goLogin() {
  uni.redirectTo({ url: '/pages/login/index' })
}
</script>

<style scoped lang="scss">
.status-panel {
  position: relative;
  overflow: hidden;
}

.status-chip {
  display: inline-flex;
  min-height: 52rpx;
  align-items: center;
  padding: 0 20rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 52rpx;
}

.status-chip.pending {
  background: rgba(10, 132, 255, 0.12);
  color: var(--wy-accent);
}

.status-chip.pass {
  background: rgba(52, 199, 89, 0.12);
  color: var(--wy-success);
}

.status-chip.reject {
  background: rgba(255, 59, 48, 0.12);
  color: var(--wy-warn);
}

.meta-list {
  margin-top: 28rpx;
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.meta-row {
  display: flex;
  gap: 24rpx;
  align-items: flex-start;
}

.meta-row.multi-line {
  align-items: flex-start;
}

.meta-label {
  width: 140rpx;
  flex: none;
  color: var(--wy-muted);
  font-size: 24rpx;
}

.meta-value {
  flex: 1;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.55;
  text-align: right;
}

.remark-text {
  text-align: left;
}

.intro-block {
  padding: 28rpx;
  color: var(--wy-ink);
  font-size: 28rpx;
  line-height: 1.7;
}

.cert-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18rpx;
  margin-top: 18rpx;
}

.cert-image {
  width: 100%;
  height: 210rpx;
  border-radius: 24rpx;
  background: #f3f4f6;
}

.access-row {
  display: flex;
  justify-content: space-between;
  gap: 20rpx;
  padding: 28rpx 28rpx 12rpx;
}

.access-label {
  color: var(--wy-muted);
  font-size: 26rpx;
}

.access-value {
  font-size: 28rpx;
  font-weight: 700;
}

.access-value.ok {
  color: var(--wy-success);
}

.access-value.fail {
  color: var(--wy-warn);
}

.access-note {
  padding: 0 28rpx 28rpx;
  color: var(--wy-ink);
  font-size: 26rpx;
  line-height: 1.55;
}
</style>
