<script setup>
import { onMounted, reactive } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载配置。', loading: false, saving: false })

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载配置...'
  try {
    await workspaceStore.loadConfig(false)
    state.mode = workspaceStore.configList.length ? 'normal' : 'empty'
    state.text = workspaceStore.configList.length ? `共 ${workspaceStore.configList.length} 项配置。` : '暂无配置。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

async function save() {
  state.saving = true
  try {
    await workspaceStore.saveConfig()
    state.mode = 'normal'
    state.text = `共 ${workspaceStore.configList.length} 项配置。`
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.saving = false
  }
}

onMounted(() => {
  if (!workspaceStore.configList.length) load()
  else {
    state.mode = 'normal'
    state.text = `当前已加载 ${workspaceStore.configList.length} 项配置。`
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">系统配置</h1>
        <p class="wy-page__desc">采用后台标准表单式布局，支持批量编辑配置项并统一提交。</p>
      </div>
      <div class="wy-toolbar">
        <el-button :loading="state.loading" @click="load">加载配置</el-button>
        <el-button type="primary" plain @click="workspaceStore.addConfigRow()">新增配置行</el-button>
        <el-button type="primary" :loading="state.saving" @click="save">保存配置</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <el-card class="wy-card" shadow="never">
      <div style="display:grid;gap:12px">
        <div
          v-for="(item, index) in workspaceStore.configList"
          :key="index"
          style="display:grid;grid-template-columns:220px minmax(260px,1fr) minmax(180px,.6fr);gap:10px"
        >
          <el-input v-model="item.configKey" placeholder="config key" />
          <el-input v-model="item.configValue" placeholder="config value" />
          <el-input v-model="item.remark" placeholder="remark" />
        </div>
      </div>
    </el-card>
  </div>
</template>
