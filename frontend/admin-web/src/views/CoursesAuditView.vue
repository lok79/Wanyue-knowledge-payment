<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载课程审核列表。', loading: false, detailLoading: false, auditLoading: false })
const activeTab = ref('all')
const detailVisible = ref(false)
const currentCourse = ref(null)
const currentReviewItem = ref(null)
const activeLessonId = ref(null)
const auditForm = reactive({ remark: '' })

const lessons = computed(() => currentCourse.value?.lessons || [])
const activeLesson = computed(() => lessons.value.find((item) => item.id === activeLessonId.value) || lessons.value[0] || null)
const totalCourseCount = computed(() => workspaceStore.courses.length)
const onShelfCourseCount = computed(() => workspaceStore.courses.filter((item) => ['ON_SHELF', 'RESHELF'].includes(item?.requestType) && item?.reviewStatus === 'PENDING').length)
const offShelfCourseCount = computed(() => workspaceStore.courses.filter((item) => item?.requestType === 'STOP_SALE' && item?.reviewStatus === 'PENDING').length)
const reviewedCourseCount = computed(() => workspaceStore.courses.filter((item) => item?.reviewStatus !== 'PENDING').length)
const filteredCourses = computed(() => {
  if (activeTab.value === 'on-shelf') {
    return workspaceStore.courses.filter((item) => ['ON_SHELF', 'RESHELF'].includes(item?.requestType) && item?.reviewStatus === 'PENDING')
  }
  if (activeTab.value === 'off-shelf') {
    return workspaceStore.courses.filter((item) => item?.requestType === 'STOP_SALE' && item?.reviewStatus === 'PENDING')
  }
  if (activeTab.value === 'reviewed') {
    return workspaceStore.courses.filter((item) => item?.reviewStatus !== 'PENDING')
  }
  return workspaceStore.courses
})
const isAuditable = computed(() => currentReviewItem.value?.reviewStatus === 'PENDING')
const isStopSaleAudit = computed(() => currentReviewItem.value?.requestType === 'STOP_SALE')
const isReshelfAudit = computed(() => currentReviewItem.value?.requestType === 'RESHELF')
const isReviewed = computed(() => currentReviewItem.value?.reviewStatus && currentReviewItem.value?.reviewStatus !== 'PENDING')
const currentAuditTypeLabel = computed(() => {
  if (isStopSaleAudit.value) return '停售审核'
  if (isReshelfAudit.value) return '重新上架审核'
  return '上架审核'
})
const currentReviewStatusLabel = computed(() => reviewStatusLabel(currentReviewItem.value))
const currentReviewStatusTone = computed(() => reviewStatusTone(currentReviewItem.value))
const passButtonText = computed(() => isStopSaleAudit.value ? '通过停售并生成编辑版' : isReshelfAudit.value ? '通过并发布新版本' : '审核通过并上架')
const rejectButtonText = computed(() => isStopSaleAudit.value ? '驳回停售申请' : isReshelfAudit.value ? '驳回重新上架申请' : '驳回课程')
const remarkPlaceholder = computed(() => {
  if (isStopSaleAudit.value) {
    return '通过可留空；驳回停售申请时请填写明确原因，例如：当前仍有推广活动，暂不建议停售。'
  }
  if (isReshelfAudit.value) {
    return '通过可留空；驳回重新上架申请时请填写明确原因，例如：新版本章节内容不完整，请继续补充后再提交。'
  }
  return '通过可留空；驳回时请填写明确原因，例如：第 2 节视频无法播放，课程信息不完整，请重新提交。'
})
const reviewResultTitle = computed(() => {
  if (!isReviewed.value) return ''
  return `${currentAuditTypeLabel.value}已${currentReviewStatusLabel.value}`
})
const reviewFrameUrl = computed(() => {
  if (!currentCourse.value || !activeLesson.value?.vodVideoId) {
    return ''
  }
  const params = new URLSearchParams({
    courseId: String(currentCourse.value.id),
    lessonId: String(activeLesson.value.id),
  })
  return `/aliplayer-review.html?${params.toString()}`
})

function formatDuration(seconds) {
  const total = Number(seconds || 0)
  if (total <= 0) return '未识别时长'
  const hour = Math.floor(total / 3600)
  const minute = Math.floor((total % 3600) / 60)
  const second = total % 60
  if (hour > 0) {
    return `${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
  }
  return `${String(minute).padStart(2, '0')}:${String(second).padStart(2, '0')}`
}

function formatDateTime(value) {
  return value || '--'
}

function lessonTypeLabel(type) {
  switch (type) {
    case 'VIDEO':
      return '视频课时'
    case 'AUDIO':
      return '音频课时'
    case 'TEXT':
      return '图文课时'
    case 'LIVE':
      return '直播课时'
    case 'EXTERNAL_VIDEO':
      return '外链视频'
    default:
      return type || '未知类型'
  }
}

function requestTypeLabel(item) {
  if (item?.requestType === 'STOP_SALE') return '停售审核'
  if (item?.requestType === 'RESHELF') return '重新上架审核'
  return '上架审核'
}

function requestTypeTone(item) {
  if (item?.requestType === 'STOP_SALE') return 'danger'
  if (item?.requestType === 'RESHELF') return 'primary'
  return 'warning'
}

function reviewStatusLabel(item) {
  switch (item?.reviewStatus) {
    case 'PASS':
      return '通过'
    case 'REJECT':
      return '驳回'
    default:
      return '待审核'
  }
}

function reviewStatusTone(item) {
  switch (item?.reviewStatus) {
    case 'PASS':
      return 'success'
    case 'REJECT':
      return 'info'
    default:
      return 'primary'
  }
}

function detailButtonText(item) {
  return item?.reviewStatus === 'PENDING' ? '查看详情并审核' : '查看审核详情'
}

function updateStateText() {
  if (state.loading) return
  if (!totalCourseCount.value) {
    state.mode = 'empty'
    state.text = '暂无课程审核记录。'
    return
  }
  if (!filteredCourses.value.length) {
    state.mode = 'empty'
    state.text = activeTab.value === 'on-shelf' ? '当前没有待处理的上架审核。'
      : activeTab.value === 'off-shelf' ? '当前没有待处理的停售审核。'
        : activeTab.value === 'reviewed' ? '当前没有已审核记录。'
          : '暂无课程审核记录。'
    return
  }
  state.mode = 'normal'
  state.text = activeTab.value === 'on-shelf' ? `当前共有 ${filteredCourses.value.length} 条上架待审申请。`
    : activeTab.value === 'off-shelf' ? `当前共有 ${filteredCourses.value.length} 条停售待审申请。`
      : activeTab.value === 'reviewed' ? `当前共有 ${filteredCourses.value.length} 条已审核记录。`
        : `共 ${totalCourseCount.value} 条课程审核记录，其中上架/重新上架待审 ${onShelfCourseCount.value} 条、停售待审 ${offShelfCourseCount.value} 条、已审核 ${reviewedCourseCount.value} 条。`
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载课程审核列表...'
  try {
    await workspaceStore.loadCourses(false)
    updateStateText()
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
    if (state.mode !== 'error') {
      updateStateText()
    }
  }
}

async function openDetail(item) {
  detailVisible.value = true
  state.detailLoading = true
  currentReviewItem.value = item
  auditForm.remark = ''
  activeLessonId.value = null
  try {
    const detail = await workspaceStore.loadPendingCourseDetail(item.id)
    currentCourse.value = detail
    activeLessonId.value = detail.lessons?.[0]?.id || null
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
    detailVisible.value = false
  } finally {
    state.detailLoading = false
  }
}

function closeDetail() {
  detailVisible.value = false
  currentCourse.value = null
  currentReviewItem.value = null
  activeLessonId.value = null
  auditForm.remark = ''
}

async function audit(action) {
  if (!currentCourse.value || !isAuditable.value) return
  const remark = auditForm.remark.trim()
  if (action === 'REJECT' && !remark) {
    workspaceStore.setNotice('error', '驳回时必须填写原因。')
    return
  }
  state.auditLoading = true
  try {
    await workspaceStore.auditCourse(currentCourse.value.id, action, remark)
    closeDetail()
    await Promise.all([load(), workspaceStore.loadDashboard(false)])
  } catch (error) {
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.auditLoading = false
  }
}

onMounted(() => {
  if (!workspaceStore.courses.length) load()
  else updateStateText()
})

watch([activeTab, totalCourseCount, reviewedCourseCount], () => {
  if (state.mode !== 'loading' && state.mode !== 'error') {
    updateStateText()
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">课程审核</h1>
        <p class="wy-page__desc">这里统一查看课程上架审核、停售审核、重新上架审核和已处理记录。待审可直接操作，已审核可回看课程内容和处理结果。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">刷新审核列表</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <div class="audit-toolbar">
        <el-radio-group v-model="activeTab" class="audit-switch" size="large">
          <el-radio-button label="all">全部 {{ totalCourseCount }}</el-radio-button>
          <el-radio-button label="on-shelf">上架审核 {{ onShelfCourseCount }}</el-radio-button>
          <el-radio-button label="off-shelf">停售审核 {{ offShelfCourseCount }}</el-radio-button>
          <el-radio-button label="reviewed">已审核 {{ reviewedCourseCount }}</el-radio-button>
        </el-radio-group>

        <div class="audit-summary">
          <span class="audit-summary__item">
            <i class="audit-summary__dot audit-summary__dot--all"></i>
            全部 {{ totalCourseCount }}
          </span>
          <span class="audit-summary__item">
            <i class="audit-summary__dot audit-summary__dot--on"></i>
            上架待审 {{ onShelfCourseCount }}
          </span>
          <span class="audit-summary__item">
            <i class="audit-summary__dot audit-summary__dot--off"></i>
            停售待审 {{ offShelfCourseCount }}
          </span>
          <span class="audit-summary__item">
            <i class="audit-summary__dot audit-summary__dot--reviewed"></i>
            已审核 {{ reviewedCourseCount }}
          </span>
        </div>
      </div>
    </el-card>

    <div class="audit-grid">
      <el-card v-for="item in filteredCourses" :key="item.id" class="wy-card course-audit-card" shadow="hover">
        <div class="course-audit-card__head">
          <img :src="item.coverUrl" :alt="item.title" class="course-audit-card__cover">
          <div class="course-audit-card__main">
            <div class="course-audit-card__top">
              <div>
                <div class="course-audit-card__title">{{ item.title }}</div>
                <div class="course-audit-card__meta">
                  讲师：{{ item.teacherName }}<br>
                  分类：{{ item.categoryName || '未分类' }}<br>
                  内容：{{ item.contentForm }} / {{ item.courseType }}<br>
                  课时：{{ item.lessonCount }} 节<br>
                  金额：{{ workspaceStore.money(item.priceCent) }}<br>
                  类型：{{ requestTypeLabel(item) }}<br>
                  状态：{{ reviewStatusLabel(item) }}<br>
                  <template v-if="item.auditedAt">处理时间：{{ formatDateTime(item.auditedAt) }}</template>
                </div>
              </div>
              <div class="course-audit-card__tags">
                <el-tag :type="requestTypeTone(item)" size="large">{{ requestTypeLabel(item) }}</el-tag>
                <el-tag :type="reviewStatusTone(item)" size="large">{{ reviewStatusLabel(item) }}</el-tag>
                <el-tag v-if="item.hasDeletedLearnedLessons && item.requestType === 'ON_SHELF'" type="danger" size="large">删过已学习课时</el-tag>
              </div>
            </div>
            <div class="course-audit-card__actions">
              <el-button type="primary" @click="openDetail(item)">{{ detailButtonText(item) }}</el-button>
            </div>
          </div>
        </div>
      </el-card>
    </div>

    <el-dialog v-model="detailVisible" class="course-detail-dialog" width="1180px" :show-close="false" destroy-on-close>
      <template #header>
        <div class="course-detail__header">
          <div>
            <div class="course-detail__eyebrow">{{ currentAuditTypeLabel }}</div>
            <h2>{{ currentCourse?.title || '课程详情' }}</h2>
            <p>{{ currentCourse?.teacherName || '讲师' }} · {{ currentCourse?.categoryName || '未分类' }} · {{ currentCourse?.lessonCount || 0 }} 节课时</p>
          </div>
          <div class="course-detail__tags">
            <el-tag :type="isStopSaleAudit ? 'danger' : isReshelfAudit ? 'primary' : 'warning'" size="large">{{ currentAuditTypeLabel }}</el-tag>
            <el-tag :type="currentReviewStatusTone" size="large">{{ currentReviewStatusLabel }}</el-tag>
            <el-tag v-if="currentReviewItem?.hasDeletedLearnedLessons && !isStopSaleAudit" type="danger" size="large">删过已学习课时</el-tag>
          </div>
        </div>
      </template>

      <div v-loading="state.detailLoading" class="course-detail__body">
        <template v-if="currentCourse">
          <section class="course-detail__overview">
            <img :src="currentCourse.coverUrl" :alt="currentCourse.title" class="course-detail__cover">
            <div class="course-detail__overview-main">
              <div class="course-info-grid">
                <div>
                  <span>课程标题</span>
                  <strong>{{ currentCourse.title }}</strong>
                </div>
                <div>
                  <span>讲师</span>
                  <strong>{{ currentCourse.teacherName }}</strong>
                </div>
                <div>
                  <span>分类</span>
                  <strong>{{ currentCourse.categoryName || '未分类' }}</strong>
                </div>
                <div>
                  <span>价格</span>
                  <strong>{{ workspaceStore.money(currentCourse.priceCent) }}</strong>
                </div>
                <div>
                  <span>课程类型</span>
                  <strong>{{ currentCourse.courseType }}</strong>
                </div>
                <div>
                  <span>内容形态</span>
                  <strong>{{ currentCourse.contentForm }}</strong>
                </div>
                <div>
                  <span>试看</span>
                  <strong>{{ currentCourse.trialEnabled ? '开启' : '关闭' }}</strong>
                </div>
                <div>
                  <span>更新时间</span>
                  <strong>{{ currentCourse.updatedAt || '--' }}</strong>
                </div>
                <div>
                  <span>审核状态</span>
                  <strong>{{ currentReviewStatusLabel }}</strong>
                </div>
                <div v-if="currentReviewItem?.auditedAt">
                  <span>处理时间</span>
                  <strong>{{ formatDateTime(currentReviewItem.auditedAt) }}</strong>
                </div>
                <div v-if="isStopSaleAudit">
                  <span>申请停售原因</span>
                  <strong>{{ currentCourse.offShelfReason || '未填写' }}</strong>
                </div>
                <div>
                  <span>已购人数</span>
                  <strong>{{ currentReviewItem?.buyCount || 0 }}</strong>
                </div>
                <div>
                  <span>支付订单数</span>
                  <strong>{{ currentReviewItem?.paidOrderCount || 0 }}</strong>
                </div>
                <div>
                  <span>支付金额</span>
                  <strong>{{ workspaceStore.money(currentReviewItem?.paidAmountCent || 0) }}</strong>
                </div>
                <div>
                  <span>近 7 天学习人数</span>
                  <strong>{{ currentReviewItem?.recentLearnerCount || 0 }}</strong>
                </div>
                <div v-if="currentReviewItem?.hasDeletedLearnedLessons && !isStopSaleAudit">
                  <span>风险提示</span>
                  <strong>注意删除的课时有学生学习过</strong>
                </div>
              </div>
            </div>
          </section>

          <section class="course-detail__content">
            <el-alert
              v-if="currentReviewItem?.hasDeletedLearnedLessons && !isStopSaleAudit"
              style="margin-bottom:16px"
              type="warning"
              :closable="false"
              show-icon
              title="注意删除的课时有学生学习过"
              :description="currentReviewItem?.deletedLearnedLessonTitles?.length
                ? `涉及已删除课时：${currentReviewItem.deletedLearnedLessonTitles.join('、')}。请结合课程整体内容判断是否通过审核。`
                : '该课程曾删除有学生学习记录的课时，请结合课程整体内容判断是否通过审核。'"
            />
            <div class="lesson-sidebar">
              <div class="course-section-title">课时目录</div>
              <div v-if="lessons.length" class="lesson-list">
                <button
                  v-for="lesson in lessons"
                  :key="lesson.id"
                  class="lesson-item"
                  :class="{ active: lesson.id === activeLesson?.id }"
                  type="button"
                  @click="activeLessonId = lesson.id"
                >
                  <div class="lesson-item__top">
                    <strong>{{ lesson.title }}</strong>
                    <el-tag :type="lesson.previewAvailable ? 'success' : 'info'" size="small">
                      {{ lesson.previewAvailable ? '启用' : '停用' }}
                    </el-tag>
                  </div>
                  <div class="lesson-item__meta">
                    {{ lessonTypeLabel(lesson.lessonType) }} · 排序 {{ lesson.sort }} · {{ formatDuration(lesson.durationSec) }}
                  </div>
                </button>
              </div>
              <el-empty v-else description="当前课程暂无课时" />
            </div>

            <div class="lesson-preview">
              <div class="course-section-title">课时内容预览</div>
              <template v-if="activeLesson">
                <div class="lesson-preview__head">
                  <div>
                    <h3>{{ activeLesson.title }}</h3>
                    <p>{{ lessonTypeLabel(activeLesson.lessonType) }} · 时长 {{ formatDuration(activeLesson.durationSec) }}</p>
                  </div>
                </div>

                <div v-if="activeLesson.lessonType === 'VIDEO' && activeLesson.vodVideoId" class="media-preview">
                  <iframe :key="reviewFrameUrl" :src="reviewFrameUrl" class="media-preview__frame" allowfullscreen />
                </div>

                <div v-else-if="activeLesson.lessonType === 'VIDEO' && activeLesson.mediaUrl" class="media-preview">
                  <video class="media-preview__native" :src="activeLesson.mediaUrl" controls preload="metadata" />
                </div>

                <div v-else-if="activeLesson.lessonType === 'AUDIO'" class="audio-preview">
                  <audio :src="activeLesson.mediaUrl" controls preload="metadata" />
                </div>

                <div v-else-if="activeLesson.lessonType === 'TEXT'" class="text-preview" v-html="activeLesson.contentHtml || '<p>暂无图文内容</p>'" />

                <div v-else-if="activeLesson.lessonType === 'EXTERNAL_VIDEO' && activeLesson.externalUrl" class="media-preview">
                  <iframe :src="activeLesson.externalUrl" class="media-preview__frame" allowfullscreen />
                </div>

                <div v-else-if="activeLesson.lessonType === 'LIVE'" class="lesson-placeholder">
                  <div class="lesson-placeholder__title">直播课时</div>
                  <div class="lesson-placeholder__desc">当前课时为直播类型，后台仅展示课时信息，请结合课程内容与直播安排进行审核。</div>
                </div>

                <div v-else class="lesson-placeholder">
                  <div class="lesson-placeholder__title">暂无可预览内容</div>
                  <div class="lesson-placeholder__desc">这个课时暂未提供可播放资源或图文内容，请检查讲师提交的数据完整性。</div>
                </div>
              </template>
              <el-empty v-else description="请选择课时查看内容" />
            </div>
          </section>

          <section class="course-detail__audit">
            <div class="course-section-title">{{ isAuditable ? '审核意见' : '处理结果' }}</div>
            <el-alert
              v-if="isAuditable && isStopSaleAudit"
              style="margin-bottom:12px"
              type="info"
              :closable="false"
              show-icon
              title="通过后课程会进入停售中，并自动生成编辑版；已购学员继续学习正式版，新用户不再可购买。"
            />
            <el-input
              v-if="isAuditable"
              v-model="auditForm.remark"
              type="textarea"
              :rows="4"
              :placeholder="remarkPlaceholder"
            />
            <el-alert
              v-else
              :title="reviewResultTitle"
              :description="currentReviewItem?.reviewRemark || '本次处理未填写审核备注。'"
              :type="currentReviewStatusTone"
              :closable="false"
              show-icon
            />
          </section>
        </template>
      </div>

      <template #footer>
        <div class="course-detail__footer">
          <el-button @click="closeDetail">关闭</el-button>
          <template v-if="isAuditable">
            <el-button type="danger" plain :loading="state.auditLoading" @click="audit('REJECT')">{{ rejectButtonText }}</el-button>
            <el-button type="primary" :loading="state.auditLoading" @click="audit('PASS')">{{ passButtonText }}</el-button>
          </template>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.audit-toolbar {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  flex-wrap: wrap;
}

.audit-switch {
  flex-wrap: wrap;
}

.audit-summary {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.audit-summary__item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 38px;
  padding: 0 14px;
  border-radius: 999px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  color: #475569;
  font-size: 14px;
  font-weight: 600;
}

.audit-summary__dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  display: inline-block;
}

.audit-summary__dot--all {
  background: #0f766e;
}

.audit-summary__dot--on {
  background: #f59e0b;
}

.audit-summary__dot--off {
  background: #ef4444;
}

.audit-summary__dot--reviewed {
  background: #2563eb;
}

.audit-grid {
  display: grid;
  gap: 16px;
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.course-audit-card__head {
  display: grid;
  grid-template-columns: 180px minmax(0, 1fr);
  gap: 18px;
  align-items: stretch;
}

.course-audit-card__cover {
  width: 100%;
  height: 180px;
  object-fit: cover;
  border-radius: 18px;
  background: #f1f5f9;
}

.course-audit-card__main {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 16px;
}

.course-audit-card__top {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.course-audit-card__tags {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-end;
}

.course-audit-card__title {
  font-size: 24px;
  font-weight: 800;
  color: #0f172a;
}

.course-audit-card__meta {
  margin-top: 10px;
  color: #64748b;
  line-height: 1.9;
  font-size: 15px;
}

.course-audit-card__actions {
  display: flex;
  gap: 12px;
}

:deep(.course-detail-dialog) {
  border-radius: 28px;
  overflow: hidden;
}

:deep(.course-detail-dialog .el-dialog__header) {
  margin: 0;
  padding: 0;
}

:deep(.course-detail-dialog .el-dialog__body) {
  padding: 24px 28px;
}

.course-detail__header {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 30px 32px;
  background:
    radial-gradient(circle at 10% 24%, rgba(245, 158, 11, 0.18), transparent 18rem),
    radial-gradient(circle at 88% 20%, rgba(59, 130, 246, 0.16), transparent 18rem),
    linear-gradient(135deg, #fffaf0 0%, #f8fafc 58%, #eff6ff 100%);
}

.course-detail__eyebrow {
  color: #b45309;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.course-detail__tags {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.course-detail__header h2 {
  margin: 8px 0;
  color: #0f172a;
  font-size: 34px;
}

.course-detail__header p {
  margin: 0;
  color: #64748b;
}

.course-detail__body {
  display: grid;
  gap: 20px;
  min-height: 420px;
}

.course-detail__overview {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 20px;
}

.course-detail__cover {
  width: 100%;
  height: 200px;
  object-fit: cover;
  border-radius: 22px;
  background: #f1f5f9;
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.08);
}

.course-info-grid {
  display: grid;
  gap: 12px;
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.course-info-grid div {
  padding: 14px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #f8fafc;
}

.course-info-grid span {
  display: block;
  color: #94a3b8;
  font-size: 12px;
}

.course-info-grid strong {
  display: block;
  margin-top: 8px;
  color: #0f172a;
  line-height: 1.6;
}

.course-detail__content {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 20px;
}

.course-section-title {
  margin-bottom: 12px;
  color: #0f172a;
  font-size: 16px;
  font-weight: 800;
}

.lesson-sidebar,
.lesson-preview,
.course-detail__audit {
  border: 1px solid #e2e8f0;
  border-radius: 22px;
  background: #fff;
  padding: 18px;
}

.lesson-list {
  display: grid;
  gap: 10px;
}

.lesson-item {
  width: 100%;
  padding: 14px;
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #f8fafc;
  cursor: pointer;
  text-align: left;
}

.lesson-item.active {
  border-color: #f59e0b;
  background: linear-gradient(135deg, #fff7ed 0%, #fffbeb 100%);
  box-shadow: 0 12px 26px rgba(245, 158, 11, 0.12);
}

.lesson-item__top {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  align-items: flex-start;
}

.lesson-item__top strong {
  color: #0f172a;
  line-height: 1.6;
}

.lesson-item__meta {
  margin-top: 8px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.7;
}

.lesson-preview__head h3 {
  margin: 0;
  color: #0f172a;
  font-size: 22px;
}

.lesson-preview__head p {
  margin: 8px 0 0;
  color: #64748b;
}

.media-preview {
  margin-top: 16px;
  overflow: hidden;
  border: 1px solid #dbeafe;
  border-radius: 22px;
  background: #0f172a;
}

.media-preview__frame,
.media-preview__native {
  display: block;
  width: 100%;
  height: 420px;
  border: 0;
  background: #0f172a;
}

.audio-preview {
  margin-top: 16px;
  padding: 22px;
  border: 1px solid #dbeafe;
  border-radius: 22px;
  background: linear-gradient(135deg, #eff6ff, #ffffff);
}

.audio-preview audio {
  width: 100%;
}

.text-preview {
  margin-top: 16px;
  padding: 20px;
  border: 1px solid #e2e8f0;
  border-radius: 22px;
  background: #f8fafc;
  color: #334155;
  line-height: 1.8;
}

.lesson-placeholder {
  margin-top: 16px;
  padding: 24px;
  border: 1px dashed #cbd5e1;
  border-radius: 22px;
  background: #f8fafc;
}

.lesson-placeholder__title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 800;
}

.lesson-placeholder__desc {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.8;
}

.course-detail__footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

@media (max-width: 1280px) {
  .audit-grid,
  .course-detail__overview,
  .course-detail__content,
  .course-info-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .audit-toolbar {
    align-items: stretch;
  }

  .audit-summary {
    width: 100%;
  }

  .course-audit-card__head {
    grid-template-columns: 1fr;
  }

  .course-audit-card__cover {
    height: 220px;
  }

  .media-preview__frame,
  .media-preview__native {
    height: 260px;
  }
}
</style>
