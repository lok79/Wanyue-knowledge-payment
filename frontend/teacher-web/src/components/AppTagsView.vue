<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Close, RefreshRight } from '@element-plus/icons-vue'

const props = defineProps({
  menus: {
    type: Array,
    required: true,
  },
})

const emit = defineEmits(['refresh'])
const route = useRoute()
const router = useRouter()
const visitedTags = ref([])

const menuMap = computed(() => new Map(props.menus.map((item) => [item.path, item])))

function addCurrentTag() {
  const menu = menuMap.value.get(route.path)
  if (!menu || visitedTags.value.some((item) => item.path === menu.path)) return
  visitedTags.value.push({ ...menu })
}

function navigate(path) {
  if (path !== route.path) {
    router.push(path)
  }
}

function closeTag(path) {
  const index = visitedTags.value.findIndex((item) => item.path === path)
  if (index < 0) return
  visitedTags.value.splice(index, 1)

  if (path === route.path) {
    const next = visitedTags.value[index] || visitedTags.value[index - 1] || menuMap.value.get('/dashboard')
    router.push(next?.path || '/dashboard')
  }
}

watch(
  () => [route.path, props.menus.length],
  addCurrentTag,
  { immediate: true },
)
</script>

<template>
  <nav class="tags-view wy-card">
    <el-scrollbar>
      <div class="tags-view__list">
        <button
          v-for="item in visitedTags"
          :key="item.path"
          class="tags-view__item"
          :class="{ active: item.path === route.path }"
          type="button"
          @click="navigate(item.path)"
        >
          <span class="tags-view__dot" />
          <span>{{ item.title }}</span>
          <el-icon v-if="visitedTags.length > 1" class="tags-view__close" @click.stop="closeTag(item.path)">
            <Close />
          </el-icon>
        </button>
      </div>
    </el-scrollbar>
    <el-button text :icon="RefreshRight" @click="emit('refresh')">刷新</el-button>
  </nav>
</template>

<style scoped>
.tags-view {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 44px;
  padding: 6px 10px;
  border-radius: 14px;
}

.tags-view__list {
  display: flex;
  gap: 8px;
  min-width: max-content;
}

.tags-view__item {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 32px;
  border: 1px solid #dbe4ee;
  border-radius: 8px;
  background: #fff;
  color: #475569;
  cursor: pointer;
  padding: 0 10px;
  transition: all 0.18s ease;
}

.tags-view__item.active {
  border-color: #c2882a;
  background: #c2882a;
  color: #fff;
}

.tags-view__dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: currentColor;
  opacity: 0.55;
}

.tags-view__close {
  border-radius: 999px;
  padding: 2px;
}

.tags-view__close:hover {
  background: rgba(255, 255, 255, 0.2);
}
</style>
