// AI 辅助生成（S4.1）：全局轻量提示状态（对应 S2.3 §6 右下角 notice）。
import { ref } from 'vue'

export interface NoticeMessage {
  id: number
  text: string
  tone: 'info' | 'success' | 'error'
}

export const currentNotice = ref<NoticeMessage | null>(null)
let seq = 0
let timer: ReturnType<typeof setTimeout> | null = null

export function showNotice(text: string, tone: 'info' | 'success' | 'error' = 'info', durationMs = 3600) {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
  const id = ++seq
  currentNotice.value = { id, text, tone }
  timer = setTimeout(() => {
    if (currentNotice.value?.id === id) {
      currentNotice.value = null
    }
  }, durationMs)
}
