<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const tableRef = ref(null)
const filters = reactive({ keyword: '' })
const state = reactive({ mode: 'empty', text: '请输入关键词后查询学员。', loading: false })

function groupStudents(records = []) {
  const groups = new Map()
  records.forEach((record) => {
    const key = record.userId || `${record.nickname || ''}-${record.mobile || ''}`
    if (!groups.has(key)) {
      groups.set(key, {
        userId: record.userId,
        nickname: record.nickname,
        mobile: record.mobile,
        courseCount: 0,
        latestBoughtAt: record.boughtAt || '',
        latestLearnAt: record.lastLearnAt || '',
        startedCourseCount: 0,
        maxProgressPercent: 0,
        courses: [],
      })
    }
    const student = groups.get(key)
    const progressPercent = Number(record.maxProgressPercent || 0)
    student.courses.push({
      courseTitle: record.courseTitle,
      boughtAt: record.boughtAt,
      maxProgressPercent: progressPercent,
      lastLearnAt: record.lastLearnAt,
    })
    student.courseCount += 1
    if (record.lastLearnAt) {
      student.startedCourseCount += 1
    }
    if ((record.boughtAt || '') > student.latestBoughtAt) {
      student.latestBoughtAt = record.boughtAt || ''
    }
    if ((record.lastLearnAt || '') > student.latestLearnAt) {
      student.latestLearnAt = record.lastLearnAt || ''
    }
    if (progressPercent > student.maxProgressPercent) {
      student.maxProgressPercent = progressPercent
    }
  })

  return Array.from(groups.values())
    .map((student) => ({
      ...student,
      courses: student.courses.sort((a, b) => (b.boughtAt || '').localeCompare(a.boughtAt || '')),
    }))
    .sort((a, b) => (b.latestBoughtAt || '').localeCompare(a.latestBoughtAt || ''))
}

function buildSummary(records = []) {
  const studentCount = groupStudents(records).length
  const recordCount = records.length
  if (!recordCount) return '暂无学员购买记录。'
  return `共 ${studentCount} 名学员，${recordCount} 条课程购买记录。`
}

const groupedStudents = computed(() => groupStudents(workspaceStore.students))

function toggleExpand(row) {
  tableRef.value?.toggleRowExpansion(row)
}

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在查询学员...'
  try {
    const result = await workspaceStore.loadStudents(filters.keyword.trim(), false)
    state.mode = workspaceStore.students.length ? 'normal' : 'empty'
    state.text = buildSummary(result.list || [])
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.students.length) load()
  else {
    state.mode = 'normal'
    state.text = buildSummary(workspaceStore.students)
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">学员管理</h1>
        <p class="wy-page__desc">按若依式查询栏 + 表格布局承载学员数据，支持手机号、昵称和课程关键字筛选。</p>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <div class="wy-form-inline">
        <el-input v-model="filters.keyword" placeholder="手机号、昵称或课程" clearable />
        <el-button type="primary" :loading="state.loading" @click="load">查询学员</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table ref="tableRef" :data="groupedStudents" border @row-click="toggleExpand">
        <el-table-column type="expand" width="56">
          <template #default="{ row }">
            <div class="student-expand">
              <div
                v-for="course in row.courses"
                :key="`${row.userId || row.mobile}-${course.courseTitle}-${course.boughtAt}`"
                class="student-expand__item"
              >
                <div class="student-expand__title">{{ course.courseTitle }}</div>
                <div class="student-expand__meta">购买时间：{{ course.boughtAt || '-' }}</div>
                <div class="student-expand__meta">学习进度：{{ course.maxProgressPercent }}%</div>
                <div class="student-expand__meta">最近学习：{{ course.lastLearnAt || '未开始' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="学员" min-width="200">
          <template #default="{ row }">
            <div class="student-cell">
              <div class="student-cell__name">{{ row.nickname }}</div>
              <div class="student-cell__meta">{{ row.mobile || '未绑定手机' }}</div>
              <div class="student-cell__count">共购买 {{ row.courseCount }} 门课程</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="课程概览" min-width="220">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">正在学习 {{ row.startedCourseCount }} / {{ row.courseCount }} 门</div>
              <div class="summary-cell__sub">最高进度 {{ row.maxProgressPercent }}%</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近购课" min-width="200">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">{{ row.latestBoughtAt || '-' }}</div>
              <div class="summary-cell__sub">点击左侧箭头查看课程明细</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近学习" min-width="200">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">{{ row.latestLearnAt || '未开始' }}</div>
              <div class="summary-cell__sub">{{ row.latestLearnAt ? '按最近学习时间汇总' : '该学员暂未开始学习' }}</div>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.student-cell {
  display: grid;
  gap: 6px;
}

.student-cell__name,
.summary-cell__main,
.student-expand__title {
  font-weight: 700;
}

.student-cell__meta,
.student-cell__count,
.summary-cell__sub,
.student-expand__meta {
  color: #64748b;
}

.summary-cell {
  display: grid;
  gap: 6px;
}

.student-expand {
  display: grid;
  gap: 12px;
  padding: 8px 12px 12px;
}

.student-expand__item {
  display: grid;
  gap: 6px;
  padding: 14px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  background: #f8fafc;
}

.student-expand__title {
  line-height: 1.6;
}
</style>
