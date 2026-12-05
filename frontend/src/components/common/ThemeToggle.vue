<!-- AI 辅助生成（S3）。 -->
<script setup lang="ts">
import { useThemeStore } from '../../stores/theme'
const theme = useThemeStore()
</script>
<template>
  <label class="theme-control">
    <span>主题</span>
    <select v-model="theme.preference" aria-label="主题">
      <option value="system">跟随系统</option>
      <option value="light">浅色</option>
      <option value="dark">深色</option>
    </select>
  </label>
</template>
