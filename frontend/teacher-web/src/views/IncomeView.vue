<script setup>
import { computed, onMounted, reactive } from 'vue'
import IncomeTrendChart from '../components/IncomeTrendChart.vue'
import PageState from '../components/PageState.vue'
import StatCard from '../components/StatCard.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击刷新收益。', loading: false })
const trend = computed(() => workspaceStore.income?.trend || [])

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载收益...'
  try {
    const data = await workspaceStore.loadIncome(false)
    state.mode = 'normal'
    state.text = data?.paidOrderCount ? '收益数据已加载。' : '收益数据已加载，近 7 日暂无已支付订单。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.income) load()
  else {
    state.mode = 'normal'
    state.text = workspaceStore.income.paidOrderCount ? '收益数据已加载。' : '收益数据已加载，近 7 日暂无已支付订单。'
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">收益统计</h1>
        <p class="wy-page__desc">汇总累计收益、本月收益、课程收入，并用组合图展示近 7 天收益金额、支付订单和平台注册用户。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">刷新收益</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="wy-grid-4">
      <StatCard title="累计收益" :value="workspaceStore.money(workspaceStore.income?.totalRevenueCent)" tone="gold" />
      <StatCard title="本月收益" :value="workspaceStore.money(workspaceStore.income?.monthRevenueCent)" tone="green" />
      <StatCard title="付费订单" :value="workspaceStore.income?.paidOrderCount ?? 0" tone="blue" />
      <StatCard title="付费学员" :value="workspaceStore.income?.studentCount ?? 0" tone="cyan" />
    </div>

    <el-card class="wy-card" shadow="never">
      <template #header>近 7 日综合趋势</template>
      <IncomeTrendChart :trend="trend" />
    </el-card>

    <el-card class="wy-card" shadow="never">
      <template #header>按课程汇总</template>
      <div v-if="workspaceStore.income?.byCourse?.length" class="wy-grid-3">
        <el-card v-for="item in workspaceStore.income.byCourse" :key="item.courseId" shadow="hover">
          <div style="font-size:18px;font-weight:700">{{ item.courseTitle }}</div>
          <div style="margin-top:8px;color:#64748b">{{ item.paidOrderCount }} 单 · {{ item.studentCount }} 人</div>
          <div style="margin-top:12px;font-size:24px;color:#16a34a">{{ workspaceStore.money(item.revenueCent) }}</div>
        </el-card>
      </div>
      <div v-else class="wy-empty-block">暂无课程收益数据</div>
    </el-card>
  </div>
</template>
