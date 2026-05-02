import { defineStore } from 'pinia'

const STORAGE_KEY = 'wanyue-admin-web-runtime'

function loadStorage() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
  } catch {
    return {}
  }
}

export const useRuntimeStore = defineStore('admin-runtime', {
  state: () => {
    const saved = loadStorage()
    return {
      baseUrl: saved.baseUrl || 'http://localhost:8080',
      sidebarCollapsed: false,
    }
  },
  actions: {
    saveSettings(payload) {
      this.baseUrl = payload.baseUrl
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ baseUrl: this.baseUrl }))
    },
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
    },
  },
})
