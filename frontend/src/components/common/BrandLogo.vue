<!-- AI 辅助生成（S4.1）：分界之门品牌标识组件（沿用 S2.3 V1.0 定稿图形）。 -->
<script setup lang="ts">
import { RouterLink } from 'vue-router'

withDefaults(defineProps<{ to?: string }>(), {
  to: '/',
})
</script>

<template>
  <RouterLink :to="to" class="brand" aria-label="Arcadia 首页">
    <svg viewBox="0 0 64 64" aria-hidden="true">
      <path
        fill="currentColor"
        d="M30 5 4 58h13L36 19l-6-14ZM39 18l21 40H47L33 31l6-13ZM24 58V44l8-9 8 9v14h-6V47l-2-3-2 3v11z"
      />
    </svg>
    ARCADIA
  </RouterLink>
</template>
