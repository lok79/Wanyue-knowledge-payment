<template>
  <view class="mine-page">
    <view class="page-shell">
      <!-- <PageHero title="我的" subtitle="账号资料、学习进度、订单和平台服务都集中在这里。" /> -->

      <view v-if="loading" class="loading-card fade-up">
        <view class="status-title">正在加载资料</view>
        <view class="status-desc">请稍候，正在同步你的账号信息。</view>
      </view>

      <view v-else-if="errorMsg" class="error-card fade-up">
        <view class="status-title">加载失败</view>
        <view class="status-desc">{{ errorMsg }}</view>
        <view class="action-stack">
          <button class="secondary-btn" @tap="loadProfile">重新加载</button>
          <button class="ghost-btn" @tap="goLogin">去登录</button>
        </view>
      </view>

      <view v-else-if="profile" class="mine-content fade-up">
        <view class="mine-hero" @tap="goProfile">
          <view class="mine-hero__top">
            <image
              v-if="profile.avatar"
              class="mine-avatar"
              :src="avatarUrl"
              mode="aspectFill"
              lazy-load="false"
            />
            <view v-else class="mine-avatar mine-avatar--placeholder">{{ profile.nickname.slice(0, 1) }}</view>

            <view class="mine-hero__main">
              <view class="mine-hero__name">{{ profile.nickname }}</view>
              <view class="mine-hero__mobile">{{ profile.mobile || '微信登录用户，暂未绑定手机号' }}</view>
            </view>

            <view class="mine-hero__status">
              <text class="mine-hero__status-pill" :class="teacherStatusClass">{{ heroActionLabel }}</text>
              <text class="mine-hero__arrow">›</text>
            </view>
          </view>

          <view class="mine-hero__stats">
            <view class="mine-hero__stat" @tap.stop="goCheckin">
              <text class="mine-hero__stat-value">{{ checkinStreak }}</text>
              <text class="mine-hero__stat-label">连续打卡</text>
            </view>
            <view class="mine-hero__stat" @tap.stop="goCertificates">
              <text class="mine-hero__stat-value">{{ certificateCount }}</text>
              <text class="mine-hero__stat-label">已获证书</text>
            </view>
            <view class="mine-hero__stat">
              <text class="mine-hero__stat-value mine-hero__stat-value--tags">{{ profileTagSummary }}</text>
              <text class="mine-hero__stat-label">个人标签</text>
            </view>
          </view>
        </view>

        <view class="quick-actions">
          <view class="quick-action" @tap="goMyCourses">
            <view class="quick-action__icon quick-action__icon--course" />
            <text class="quick-action__label">我的课程</text>
            <text class="quick-action__desc">查看进度</text>
          </view>
          <view class="quick-action" @tap="goOrders">
            <view class="quick-action__icon quick-action__icon--order" />
            <text class="quick-action__label">我的订单</text>
            <text class="quick-action__desc">支付与历史</text>
          </view>
          <view class="quick-action" @tap="goFavorites">
            <view class="quick-action__icon quick-action__icon--favorite" />
            <text class="quick-action__label">我的收藏</text>
            <text class="quick-action__desc">想学先收着</text>
          </view>
          <view class="quick-action" @tap="goCheckin">
            <view class="quick-action__icon quick-action__icon--checkin" />
            <text class="quick-action__label">学习打卡</text>
            <text class="quick-action__desc">坚持{{ checkinStreak }}天</text>
          </view>
        </view>

        <view class="panel-card">
          <view class="panel-card__head">
            <view class="panel-card__kicker">LEARNING</view>
            <view class="panel-card__title">学习服务</view>
          </view>

          <view class="panel-list">
            <view class="panel-row" @tap="goCertificates">
              <view class="panel-row__label">我的证书</view>
              <view class="panel-row__value">{{ certificateCount }} 张已获得</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="goLiveSquare">
              <view class="panel-row__label">直播广场</view>
              <view class="panel-row__value">公开直播与会员直播</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="goNews">
              <view class="panel-row__label">资讯公告</view>
              <view class="panel-row__value">平台内容与学习动态</view>
              <text class="panel-row__arrow">›</text>
            </view>
          </view>
        </view>

        <view class="panel-card">
          <view class="panel-card__head">
            <view class="panel-card__kicker">ACCOUNT</view>
            <view class="panel-card__title">账户设置</view>
          </view>

          <view class="panel-list">
            <view v-if="profile.mobile" class="panel-row" @tap="goPasswordSettings">
              <view class="panel-row__label">{{ passwordActionLabel }}</view>
              <view class="panel-row__value">{{ passwordActionDesc }}</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="goTeacherAuth">
              <view class="panel-row__label">讲师认证</view>
              <view class="panel-row__value" :class="teacherStatusClass">{{ teacherAuthLabel }}</view>
              <text class="panel-row__arrow">›</text>
            </view>
          </view>
        </view>

        <view class="panel-card">
          <view class="panel-card__head">
            <view class="panel-card__kicker">SUPPORT</view>
            <view class="panel-card__title">帮助与反馈</view>
          </view>

          <view class="panel-list">
            <view class="panel-row" @tap="goFeedback">
              <view class="panel-row__label">意见反馈</view>
              <view class="panel-row__value">提交问题与截图</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="goReports">
              <view class="panel-row__label">举报记录</view>
              <view class="panel-row__value">查看投诉与处理进度</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="loadProfile">
              <view class="panel-row__label">刷新资料</view>
              <view class="panel-row__value">同步最新账户状态</view>
              <text class="panel-row__arrow">›</text>
            </view>
            <view class="panel-row" @tap="logout">
              <view class="panel-row__label panel-row__label--danger">退出登录</view>
              <view class="panel-row__value panel-row__value--danger">安全退出当前账号</view>
              <text class="panel-row__arrow panel-row__arrow--danger">›</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <BottomNavBar active="mine" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { ApiError } from '@/api/http'
import { getCheckinStatus } from '@/api/checkin'
import { getCertificates } from '@/api/learn'
import BottomNavBar from '@/components/navigation/BottomNavBar.vue'
import PageHero from '@/components/ui/PageHero.vue'
import { formatProfileTagSummary } from '@/constants/profile-tags'
import { LAST_LOGIN_AT_KEY, LAST_LOGIN_METHOD_KEY } from '@/constants/storage'
import { useAuthStore } from '@/stores/auth'
import { resolveImageUrl } from '@/utils/media'
import { buildOnboardingUrl, needsProfileOnboarding } from '@/utils/onboarding'
import { notifySessionCleared } from '@/utils/session'

const authStore = useAuthStore()
const loading = ref(false)
const errorMsg = ref('')
const checkinStreak = ref(0)
const certificateCount = ref(0)
const profile = computed(() => authStore.profile)
const loginMethod = computed(() => String(uni.getStorageSync(LAST_LOGIN_METHOD_KEY) || ''))
const mobileLoginBypassActive = computed(() => {
  if (loginMethod.value !== 'MOBILE_CODE') {
    return false
  }
  const parsed = Number(String(uni.getStorageSync(LAST_LOGIN_AT_KEY) || '0'))
  return Number.isFinite(parsed) && parsed > 0 && Date.now() - parsed <= 60 * 1000
})
const avatarUrl = computed(() => resolveImageUrl(profile.value?.avatar, 'avatar'))
const profileTagSummary = computed(() => formatProfileTagSummary(profile.value?.profileTags, '未设置'))
const shouldUpdatePassword = computed(() => Boolean(profile.value?.hasPassword) && loginMethod.value !== 'MOBILE_CODE')
const passwordActionLabel = computed(() => shouldUpdatePassword.value ? '更新密码' : '设置密码')
const passwordActionDesc = computed(() => {
  if (mobileLoginBypassActive.value) {
    return '短信登录后 1 分钟内可直接设置新密码'
  }
  return shouldUpdatePassword.value ? '验证手机号' : '验证手机号'
})
const teacherAuthLabel = computed(() => {
  switch (profile.value?.teacherAuthStatus) {
    case 1:
      return '审核中'
    case 2:
      return '已通过'
    case 3:
      return '已驳回'
    default:
      return '去申请'
  }
})
const heroActionLabel = computed(() => {
  if ((profile.value?.teacherAuthStatus || 0) === 0) {
    return '去修改'
  }
  return teacherAuthLabel.value
})
const teacherStatusClass = computed(() => ({
  'teacher-status--success': profile.value?.teacherAuthStatus === 2,
  'teacher-status--warn': profile.value?.teacherAuthStatus === 3,
  'teacher-status--pending': profile.value?.teacherAuthStatus === 1,
}))

onShow(() => {
  if (!authStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (needsProfileOnboarding(authStore.profile)) {
    uni.reLaunch({ url: buildOnboardingUrl('/pages/mine/index') })
    return
  }
  loadProfile()
  loadCheckin()
  loadCertificates()
})

async function loadProfile() {
  if (!authStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  loading.value = true
  errorMsg.value = ''
  try {
    const profile = await authStore.refreshProfile()
    if (needsProfileOnboarding(profile)) {
      uni.reLaunch({ url: buildOnboardingUrl('/pages/mine/index') })
      return
    }
  } catch (error) {
    if (!authStore.isLoggedIn) {
      return
    }
    errorMsg.value = error instanceof ApiError ? error.message : '资料加载失败'
  } finally {
    loading.value = false
  }
}

function goLogin() {
  uni.reLaunch({ url: '/pages/login/index' })
}

function goProfile() {
  uni.navigateTo({ url: '/pages/profile/index' })
}

function goPasswordSettings() {
  uni.navigateTo({ url: '/pages/security/password' })
}

function goTeacherAuth() {
  const status = profile.value?.teacherAuthStatus || 0
  uni.navigateTo({ url: status === 0 ? '/pages/teacher-auth/apply' : '/pages/teacher-auth/status' })
}

function goOrders() {
  uni.navigateTo({ url: '/pages/order/list' })
}

function goMyCourses() {
  uni.navigateTo({ url: '/pages/learn/index' })
}

function goCertificates() {
  uni.navigateTo({ url: '/pages/certificate/list' })
}

function goFavorites() {
  uni.navigateTo({ url: '/pages/favorite/index' })
}

function goNews() {
  uni.navigateTo({ url: '/pages/news/list' })
}

function goLiveSquare() {
  uni.navigateTo({ url: '/pages/live/square' })
}

function goFeedback() {
  uni.navigateTo({ url: '/pages/feedback/index' })
}

function goReports() {
  uni.navigateTo({ url: '/pages/report/list' })
}

function goCheckin() {
  uni.navigateTo({ url: '/pages/checkin/index' })
}

async function loadCheckin() {
  try {
    const status = await getCheckinStatus()
    checkinStreak.value = status.streakDays
  } catch {
    // silently ignore checkin load failures on the mine page
  }
}

async function loadCertificates() {
  try {
    const data = await getCertificates()
    certificateCount.value = data.list.length
  } catch {
    certificateCount.value = 0
  }
}

function logout() {
  uni.showModal({
    title: '退出登录',
    content: '退出后需要重新登录才能查看个人资料。',
    success: (result) => {
      if (result.confirm) {
        authStore.clearSession()
        notifySessionCleared()
        uni.reLaunch({ url: '/pages/login/index' })
      }
    },
  })
}
</script>

<style scoped lang="scss">
.mine-page {
  min-height: 100vh;
  padding-bottom: calc(136rpx + env(safe-area-inset-bottom));
}

.mine-content {
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.mine-hero {
  overflow: hidden;
  padding: 28rpx;
  border-radius: 38rpx;
  background:
    radial-gradient(circle at 82% 14%, rgba(255, 203, 137, 0.28), transparent 16%),
    linear-gradient(135deg, #ff926d 0%, var(--wy-accent) 56%, #f14f4b 100%);
  box-shadow: 0 28rpx 72rpx rgba(251, 84, 79, 0.22);
}

.mine-hero__top {
  display: grid;
  grid-template-columns: 116rpx minmax(0, 1fr) auto;
  gap: 18rpx;
  align-items: center;
}

.mine-avatar {
  width: 116rpx;
  height: 116rpx;
  border-radius: 36rpx;
  background: rgba(255, 255, 255, 0.2);
  border: 4rpx solid rgba(255, 255, 255, 0.28);
}

.mine-avatar--placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #ffffff;
  font-size: 44rpx;
  font-weight: 900;
}

.mine-hero__main {
  min-width: 0;
}

.mine-hero__name {
  color: #ffffff;
  font-size: 40rpx;
  font-weight: 900;
}

.mine-hero__mobile {
  margin-top: 10rpx;
  color: rgba(255, 247, 239, 0.9);
  font-size: 24rpx;
  line-height: 1.5;
}

.mine-hero__status {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.mine-hero__status-pill {
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  color: #fffdf8;
  font-size: 20rpx;
  font-weight: 800;
}

.mine-hero__arrow {
  color: rgba(255, 247, 239, 0.86);
  font-size: 28rpx;
}

.mine-hero__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14rpx;
  margin-top: 24rpx;
}

.mine-hero__stat {
  padding: 18rpx 14rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.14);
}

.mine-hero__stat-value {
  display: block;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 900;
  line-height: 1.2;
}

.mine-hero__stat-value--tags {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 28rpx;
}

.mine-hero__stat-label {
  display: block;
  margin-top: 8rpx;
  color: rgba(255, 247, 239, 0.9);
  font-size: 20rpx;
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14rpx;
}

.quick-action {
  display: flex;
  min-height: 172rpx;
  flex-direction: column;
  justify-content: center;
  gap: 10rpx;
  padding: 18rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 30rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--wy-shadow-soft);
}

.quick-action__icon {
  position: relative;
  width: 56rpx;
  height: 56rpx;
  border-radius: 18rpx;
}

.quick-action__icon--course {
  background: linear-gradient(135deg, #ff8c61, var(--wy-accent));
}

.quick-action__icon--order {
  background: linear-gradient(135deg, #ffb55f, #ff9350);
}

.quick-action__icon--favorite {
  background: linear-gradient(135deg, #8a90ff, #6f72ff);
}

.quick-action__icon--checkin {
  background: linear-gradient(135deg, #69d3b0, #3fb98e);
}

.quick-action__icon::before,
.quick-action__icon::after {
  content: '';
  position: absolute;
  box-sizing: border-box;
}

.quick-action__icon--course::before {
  left: 14rpx;
  top: 14rpx;
  width: 28rpx;
  height: 20rpx;
  border: 3rpx solid rgba(255, 255, 255, 0.92);
  border-radius: 5rpx;
}

.quick-action__icon--course::after {
  right: 12rpx;
  top: 12rpx;
  width: 6rpx;
  height: 24rpx;
  border-left: 3rpx solid rgba(255, 255, 255, 0.92);
}

.quick-action__icon--order::before {
  left: 14rpx;
  top: 12rpx;
  width: 28rpx;
  height: 30rpx;
  border: 3rpx solid rgba(255, 255, 255, 0.92);
  border-radius: 6rpx;
}

.quick-action__icon--order::after {
  left: 19rpx;
  top: 19rpx;
  width: 18rpx;
  height: 3rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 8rpx 0 0 rgba(255, 255, 255, 0.92);
}

.quick-action__icon--favorite::before {
  left: 17rpx;
  top: 16rpx;
  width: 22rpx;
  height: 22rpx;
  background: rgba(255, 255, 255, 0.94);
  clip-path: polygon(50% 100%, 0 45%, 16% 14%, 50% 32%, 84% 14%, 100% 45%);
}

.quick-action__icon--checkin::before {
  left: 16rpx;
  top: 12rpx;
  width: 24rpx;
  height: 28rpx;
  border: 3rpx solid rgba(255, 255, 255, 0.92);
  border-radius: 6rpx;
}

.quick-action__icon--checkin::after {
  left: 22rpx;
  top: 6rpx;
  width: 12rpx;
  height: 8rpx;
  border-top: 3rpx solid rgba(255, 255, 255, 0.92);
  border-left: 3rpx solid rgba(255, 255, 255, 0.92);
  border-right: 3rpx solid rgba(255, 255, 255, 0.92);
  border-radius: 8rpx 8rpx 0 0;
}

.quick-action__label {
  color: var(--wy-ink);
  font-size: 24rpx;
  font-weight: 800;
}

.quick-action__desc {
  color: var(--wy-muted);
  font-size: 20rpx;
  line-height: 1.4;
}

.panel-card {
  padding: 26rpx;
  border: 1rpx solid var(--wy-line);
  border-radius: 34rpx;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--wy-shadow-soft);
}

.panel-card__kicker {
  color: #ba9280;
  font-size: 18rpx;
  font-weight: 800;
  letter-spacing: 2.4rpx;
}

.panel-card__title {
  margin-top: 8rpx;
  color: var(--wy-ink);
  font-size: 34rpx;
  font-weight: 900;
}

.panel-list {
  overflow: hidden;
  margin-top: 18rpx;
  border-radius: 28rpx;
  background: #fffaf7;
}

.panel-row {
  display: grid;
  grid-template-columns: 1fr minmax(0, 230rpx) 24rpx;
  gap: 14rpx;
  align-items: center;
  min-height: 102rpx;
  padding: 0 24rpx;
  border-bottom: 1rpx solid rgba(119, 69, 41, 0.08);
}

.panel-row:last-child {
  border-bottom: 0;
}

.panel-row__label {
  color: var(--wy-ink);
  font-size: 28rpx;
  font-weight: 800;
}

.panel-row__value {
  color: var(--wy-muted);
  font-size: 22rpx;
  line-height: 1.45;
  text-align: right;
}

.panel-row__arrow {
  color: #c7b3a7;
  font-size: 28rpx;
  text-align: right;
}

.panel-row__label--danger,
.panel-row__value--danger,
.panel-row__arrow--danger {
  color: #ef5a58;
}

.teacher-status--success {
  color: #16a56b;
}

.teacher-status--warn {
  color: var(--wy-warn);
}

.teacher-status--pending {
  color: #dc8a24;
}
</style>
