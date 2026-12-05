<!-- AI 辅助生成（S4.2）：缺失/加载失败图片使用诚实占位，不模拟上传。 -->
<script setup lang="ts">
import { ref, watch } from 'vue'
const props = defineProps<{ url?: string | null; alt: string }>()
const broken = ref(false)
watch(() => props.url, () => { broken.value = false })
</script>
<template>
  <div class="art">
    <img v-if="url && !broken" :src="url" :alt="alt" loading="lazy" @error="broken = true" />
    <div v-else class="art-placeholder"><span>ARCADIA</span><span>{{ alt }} · 暂无图片</span></div>
  </div>
</template>
