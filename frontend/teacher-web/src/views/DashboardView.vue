<script setup>
import { onMounted, reactive } from 'vue'
import PageState from '../components/PageState.vue'
import StatCard from '../components/StatCard.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '登录成功后自动校验讲师角色并加载工作台。', loading: false })

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在校验讲师权限并加载工作台...'
  try {
    await workspaceStore.bootstrap()
    state.mode = 'normal'
    state.text = '教师工作台已加载。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
    workspaceStore.setNotice('error', error.message)
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.income && !workspaceStore.courses.length) load()
  else {
    state.mode = 'normal'
    state.text = '教师工作台已加载。'
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">教师看板</h1>
        <p class="wy-page__desc">按若依式工作区组织教师端入口，汇总课程、学员、收益和直播占位入口。</p>
      </div>
      <!-- <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">进入教师端</el-button>
      </div>
       -->
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="wy-grid-4">
      <StatCard v-for="card in workspaceStore.dashboardCards" :key="card.label" :title="card.label" :value="card.value" :tone="card.tone" />
    </div>

    <el-card class="wy-card" shadow="never">
      <template #header>直播占位入口</template>
      <el-alert title="独立直播已从课程中拆出，请前往“直播管理”维护公开直播与会员直播。" type="info" :closable="false" show-icon />
    </el-card>
  </div>
</template>
