<!-- AI 辅助生成（S3/S4.1）：主题切换控件（跟随系统 / 深色 / 浅色）。 -->
<script setup lang="ts">
import { useThemeStore } from '../../stores/theme'

const theme = useThemeStore()
</script>

<template>
  <label class="theme-control">
    <span class="mobile-hide">主题</span>
    <select v-model="theme.preference" class="theme-select" aria-label="主题">
      <option value="system">跟随系统</option>
      <option value="dark">深色主题</option>
      <option value="light">浅色主题</option>
    </select>
  </label>
</template>
