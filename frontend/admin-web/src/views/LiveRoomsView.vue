<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const tableRef = ref(null)
const filters = reactive({
  liveStatus: '',
  accessType: '',
})
const state = reactive({ mode: 'empty', text: '请先查询直播数据。', loading: false })
const rooms = ref([])

const liveStatusOptions = [
  { label: '全部状态', value: '' },
  { label: '未开始', value: 0 },
  { label: '直播中', value: 1 },
  { label: '已结束', value: 2 },
]

const accessTypeOptions = [
  { label: '全部权限', value: '' },
  { label: '公开直播', value: 'PUBLIC' },
  { label: '会员直播', value: 'TEACHER_MEMBER' },
]

function groupRooms(records = []) {
  const groups = new Map()
  records.forEach((record) => {
    const key = record.teacherId || `teacher-${record.teacherName || '讲师'}`
    if (!groups.has(key)) {
      groups.set(key, {
        teacherId: record.teacherId,
        teacherName: record.teacherName || '未命名讲师',
        roomCount: 0,
        latestStartTime: record.startTime || '',
        liveCount: 0,
        upcomingCount: 0,
        endedCount: 0,
        publicCount: 0,
        memberCount: 0,
        reservationCount: 0,
        rooms: [],
      })
    }

    const teacher = groups.get(key)
    teacher.rooms.push(record)
    teacher.roomCount += 1
    teacher.reservationCount += Number(record.reservationCount || 0)
    if ((record.startTime || '') > teacher.latestStartTime) {
      teacher.latestStartTime = record.startTime || ''
    }
    if (record.liveStatus === 1) teacher.liveCount += 1
    else if (record.liveStatus === 2) teacher.endedCount += 1
    else teacher.upcomingCount += 1

    if (record.accessType === 'TEACHER_MEMBER') teacher.memberCount += 1
    else teacher.publicCount += 1
  })

  return Array.from(groups.values())
    .map((teacher) => ({
      ...teacher,
      rooms: teacher.rooms.sort((a, b) => (b.startTime || '').localeCompare(a.startTime || '')),
    }))
    .sort((a, b) => (b.latestStartTime || '').localeCompare(a.latestStartTime || ''))
}

function buildSummary(records = []) {
  if (!records.length) return '当前没有匹配的直播场次。'
  const teacherCount = groupRooms(records).length
  return `共 ${teacherCount} 位讲师，${records.length} 场直播。`
}

const groupedTeachers = computed(() => groupRooms(rooms.value))

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载直播列表...'
  try {
    const result = await workspaceStore.api().getLiveRooms({
      liveStatus: filters.liveStatus === '' ? '' : Number(filters.liveStatus),
      accessType: filters.accessType,
    })
    rooms.value = result.list || []
    state.mode = rooms.value.length ? 'normal' : 'empty'
    state.text = rooms.value.length ? buildSummary(result.list || []) : '当前没有匹配的直播场次。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

function accessText(value) {
  return value === 'TEACHER_MEMBER' ? '会员直播' : '公开直播'
}

function statusText(value) {
  return ['未开始', '直播中', '已结束'][value] || '未知状态'
}

function toggleExpand(row) {
  tableRef.value?.toggleRowExpansion(row)
}

onMounted(load)
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">直播管理</h1>
        <p class="wy-page__desc">后台统一查看公开直播与会员直播，辅助运营巡检、审核和后续治理。</p>
      </div>
    </div>

    <el-card class="wy-card" shadow="never">
      <div class="wy-form-inline">
        <el-select v-model="filters.liveStatus" placeholder="直播状态" clearable style="width: 180px">
          <el-option v-for="item in liveStatusOptions" :key="String(item.value)" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="filters.accessType" placeholder="权限类型" clearable style="width: 180px">
          <el-option v-for="item in accessTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" :loading="state.loading" @click="load">查询直播</el-button>
      </div>
    </el-card>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <el-table ref="tableRef" :data="groupedTeachers" border @row-click="toggleExpand">
        <el-table-column type="expand" width="56">
          <template #default="{ row }">
            <div class="teacher-expand">
              <div
                v-for="room in row.rooms"
                :key="room.id"
                class="teacher-expand__item"
              >
                <div class="teacher-expand__head">
                  <div class="live-main">
                    <div class="live-main__title">{{ room.title }}</div>
                    <div class="live-main__meta">{{ room.summary || '未填写直播简介' }}</div>
                  </div>
                  <div class="teacher-expand__tags">
                    <el-tag :type="room.accessType === 'TEACHER_MEMBER' ? 'warning' : 'success'">{{ accessText(room.accessType) }}</el-tag>
                    <el-tag :type="room.liveStatus === 1 ? 'danger' : room.liveStatus === 2 ? 'info' : 'primary'">{{ statusText(room.liveStatus) }}</el-tag>
                    <el-tag :type="room.squareVisible ? 'success' : 'info'">{{ room.squareVisible ? '广场展示' : '广场隐藏' }}</el-tag>
                  </div>
                </div>
                <div class="teacher-expand__grid">
                  <div class="detail-cell">
                    <div class="detail-cell__label">开始时间</div>
                    <div class="detail-cell__value">{{ room.startTime || '-' }}</div>
                  </div>
                  <div class="detail-cell">
                    <div class="detail-cell__label">结束时间</div>
                    <div class="detail-cell__value">{{ room.endTime || '-' }}</div>
                  </div>
                  <div class="detail-cell">
                    <div class="detail-cell__label">预约人数</div>
                    <div class="detail-cell__value">{{ room.reservationCount }}</div>
                  </div>
                  <div class="detail-cell">
                    <div class="detail-cell__label">课程关联</div>
                    <div class="detail-cell__value">{{ room.courseTitle || '独立直播' }}</div>
                  </div>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="讲师" min-width="220">
          <template #default="{ row }">
            <div class="teacher-cell">
              <div class="teacher-cell__name">{{ row.teacherName }}</div>
              <div class="teacher-cell__meta">名下共 {{ row.roomCount }} 场直播</div>
              <div class="teacher-cell__meta">点击左侧箭头展开直播列表</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="直播概览" min-width="220">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">直播中 {{ row.liveCount }} / 共 {{ row.roomCount }} 场</div>
              <div class="summary-cell__sub">未开始 {{ row.upcomingCount }} 场，已结束 {{ row.endedCount }} 场</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="权限分布" min-width="180">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">公开 {{ row.publicCount }} 场，会员 {{ row.memberCount }} 场</div>
              <div class="summary-cell__sub">按讲师维度聚合展示</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近排期" min-width="200">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">{{ row.latestStartTime || '-' }}</div>
              <div class="summary-cell__sub">按直播开始时间倒序排列</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="预约汇总" min-width="160">
          <template #default="{ row }">
            <div class="summary-cell">
              <div class="summary-cell__main">{{ row.reservationCount }}</div>
              <div class="summary-cell__sub">该讲师全部直播预约人数</div>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.teacher-cell,
.summary-cell,
.live-main {
  display: grid;
  gap: 6px;
}

.teacher-cell__name,
.summary-cell__main,
.live-main__title,
.detail-cell__value {
  font-weight: 700;
}

.teacher-cell__meta,
.summary-cell__sub,
.live-main__meta {
  color: #64748b;
  line-height: 1.6;
}

.teacher-expand {
  display: grid;
  gap: 12px;
  padding: 8px 12px 12px;
}

.teacher-expand__item {
  display: grid;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  background: #f8fafc;
}

.teacher-expand__head {
  display: flex;
  gap: 16px;
  justify-content: space-between;
  align-items: flex-start;
}

.teacher-expand__tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.teacher-expand__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.detail-cell {
  display: grid;
  gap: 6px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #ffffff;
}

.detail-cell__label {
  color: #94a3b8;
  font-size: 13px;
}

.detail-cell__value {
  color: #0f172a;
  line-height: 1.5;
}

@media (max-width: 960px) {
  .teacher-expand__head {
    flex-direction: column;
  }

  .teacher-expand__tags {
    justify-content: flex-start;
  }

  .teacher-expand__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
