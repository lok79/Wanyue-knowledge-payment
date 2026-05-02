<script setup>
import { onMounted, reactive } from 'vue'
import PageState from '../components/PageState.vue'
import { useWorkspaceStore } from '../stores/workspace'

const workspaceStore = useWorkspaceStore()
const state = reactive({ mode: 'empty', text: '点击加载内容。', loading: false })

async function load() {
  state.loading = true
  state.mode = 'loading'
  state.text = '正在加载内容...'
  try {
    const result = await workspaceStore.loadNews(false)
    state.mode = workspaceStore.news.length ? 'normal' : 'empty'
    state.text = workspaceStore.news.length ? `共 ${result.total} 条内容。` : '暂无内容。'
  } catch (error) {
    state.mode = 'error'
    state.text = error.message
  } finally {
    state.loading = false
  }
}

onMounted(() => {
  if (!workspaceStore.news.length) load()
  else {
    state.mode = 'normal'
    state.text = `当前已加载 ${workspaceStore.news.length} 条内容。`
  }
})
</script>

<template>
  <div class="wy-page">
    <div class="wy-page__header">
      <div>
        <h1 class="wy-page__title">内容审核</h1>
        <p class="wy-page__desc">当前内容域以资讯为主，采用后台卡片列表展示草稿和已发布内容。</p>
      </div>
      <div class="wy-toolbar">
        <el-button type="primary" :loading="state.loading" @click="load">加载内容</el-button>
      </div>
    </div>

    <PageState :mode="state.mode" :text="state.text" />

    <div class="wy-grid-3">
      <el-card v-for="item in workspaceStore.news" :key="item.id" class="wy-card" shadow="hover">
        <div style="display:flex;justify-content:space-between;gap:12px;align-items:flex-start">
          <div>
            <div style="font-size:18px;font-weight:700">{{ item.title }}</div>
            <div style="margin-top:8px;color:#64748b;line-height:1.8">{{ item.summary || '无摘要' }}</div>
            <div style="margin-top:8px;color:#94a3b8">发布时间：{{ item.publishAt || '未发布' }}</div>
          </div>
          <el-tag :type="item.publishAt ? 'success' : 'warning'">{{ item.publishAt ? '已发布' : '草稿/待发布' }}</el-tag>
        </div>
      </el-card>
    </div>
  </div>
</template>
