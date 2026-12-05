<!-- AI 辅助生成（S4.2）：公开目录卡片，点击后才请求产生 VIEW 的详情。 -->
<script setup lang="ts">
import { RouterLink } from 'vue-router'
import type { GameCard } from '../../types/catalog'
import CatalogArt from './CatalogArt.vue'
import PriceDisplay from './PriceDisplay.vue'
defineProps<{ game: GameCard }>()
</script>
<template>
  <RouterLink class="game-card" :to="'/games/' + game.id">
    <CatalogArt :url="game.coverUrl" :alt="game.name" />
    <p class="kind">{{ game.categories.map(t => t.name).join(' · ') || '游戏' }}</p>
    <h3>{{ game.name }}</h3>
    <PriceDisplay :original-price="game.originalPrice" :current-price="game.currentPrice" :discount-percent="game.discountPercent" />
  </RouterLink>
</template>
