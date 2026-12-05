// AI 辅助生成（S3）：非敏感主题偏好持久化，并同步 Element Plus 的 dark class。
import { computed, onScopeDispose, ref, watchEffect } from 'vue'
import { defineStore } from 'pinia'

type Theme = 'system' | 'light' | 'dark'
const key = 'arcadia-theme'

export const useThemeStore = defineStore('theme', () => {
  const stored = localStorage.getItem(key)
  const preference = ref<Theme>(stored === 'dark' || stored === 'light' ? stored : 'system')
  const media = window.matchMedia('(prefers-color-scheme: dark)')
  const systemDark = ref(media.matches)
  const onChange = (event: MediaQueryListEvent) => { systemDark.value = event.matches }
  media.addEventListener('change', onChange)
  onScopeDispose(() => media.removeEventListener('change', onChange))
  const resolved = computed(() => preference.value === 'system'
    ? (systemDark.value ? 'dark' : 'light')
    : preference.value)
  watchEffect(() => {
    document.documentElement.dataset.theme = resolved.value
    document.documentElement.classList.toggle('dark', resolved.value === 'dark')
    localStorage.setItem(key, preference.value)
  })
  return { preference, resolved }
})
