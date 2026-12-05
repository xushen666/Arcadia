<!-- AI 辅助生成（S4.1）：右下角状态提示框（S2.3 §6）。 -->
<script setup lang="ts">
import { currentNotice } from '../../utils/notify'
</script>

<template>
  <div
    v-if="currentNotice"
    class="notice"
    :class="currentNotice.tone"
    role="status"
    aria-live="polite"
  >
    {{ currentNotice.text }}
  </div>
</template>
