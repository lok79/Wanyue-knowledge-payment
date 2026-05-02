<script setup>
import { computed, onMounted, reactive } from 'vue'
import PageState from '../components/PageState.vue'
import RevenueTrendChart from '../components/RevenueTrendChart.vue'
import StatCard from '../components/StatCard.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '登录成功后自动携带 JWT 加载看板。', loading: false })
const trend = computed(() => workspaceStore.dashboard?.revenueTrend || [])

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载看板...'
  try {
    await workspaceStore.loadDashboard(false)
    state.mode = 'normal'
    state.text = '看板数据已加载。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.dashboard) {
    load()
  } else {
    state.mode = 'normal'
    state.text = '看板数据已加载。'
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">数据看板</h1>
        <p class="wy-page__desc"></p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">刷新看板</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="wy-grid-4">
      <StatCard v-for="card in workspaceStore.dashboardCards" :key="card.title || card.label" :title="card.label" :value="card.value" :tone="card.tone" />
    </div>

    <el-card class="wy-card" shadow="never">
      <template #header>近 7 日收入趋势</template>
      <RevenueTrendChart :trend="trend" />
    </el-card>
  </div>
</template>
