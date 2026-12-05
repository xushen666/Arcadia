<!-- AI 辅助生成（S4.2）：展示服务端原价、有效售价及折扣，不计算成交金额。 -->
<script setup lang="ts">
defineProps<{ originalPrice: string; currentPrice: string | null; discountPercent?: number }>()
</script>
<template>
  <div class="price">
    <span v-if="discountPercent && discountPercent > 0" class="discount">-{{ discountPercent }}%</span>
    <del v-if="currentPrice !== null && currentPrice !== originalPrice">¥{{ originalPrice }}</del>
    <span>{{ currentPrice === null ? '未在售' : currentPrice === '0.00' ? '免费' : '¥' + currentPrice }}</span>
  </div>
</template>
