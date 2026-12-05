<!-- AI 辅助生成（S4.2）：首页只使用 API-12 的 GameCard，不预取详情。 -->
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useGameStates } from '../../composables/useGameStates'
import { fetchHome } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import type { HomeResult } from '../../types/catalog'
import GameCard from '../../components/store/GameCard.vue'
import CatalogArt from '../../components/store/CatalogArt.vue'
import PriceDisplay from '../../components/store/PriceDisplay.vue'
const home = ref<HomeResult | null>(null)
const {states}=useGameStates(computed(()=>home.value?[...home.value.featured,...home.value.popular,...home.value.discounted,...home.value.newReleases].map(g=>g.id):[]))
const selected = ref(0)
const featured = computed(() => home.value?.featured[selected.value])
const sections = computed(() => home.value ? [
  { title: '热门游戏', items: home.value.popular, query: { sortBy: 'SALES' } },
  { title: '特惠游戏', items: home.value.discounted, query: { discountOnly: 'true' } },
  { title: '新品游戏', items: home.value.newReleases, query: { sortBy: 'RELEASE_DATE' } },
] : [])
const loading = ref(false), error = ref('')
async function load() {
  loading.value = true; error.value = ''
  try { home.value = await fetchHome(); selected.value = 0 }
  catch (e) { error.value = describeRequestError(e) }
  finally { loading.value = false }
}
onMounted(load)
</script>
<template>
  <section v-if="loading" class="empty" role="status">正在加载商城…</section>
  <section v-else-if="error" class="empty" role="alert"><p>{{ error }}</p><button class="btn secondary" @click="load">重试</button></section>
  <template v-else-if="home">
    <section v-if="featured" class="hero" aria-label="精选推荐">
      <div class="feature">
        <div class="feature-copy">
          <p class="eyebrow">精选推荐 · ARCADIA</p>
          <h1>{{ featured.name }}</h1>
          <p class="zh">{{ featured.categories.map(t => t.name).join(' · ') }}</p>
          <PriceDisplay :original-price="featured.originalPrice" :current-price="featured.currentPrice" :discount-percent="featured.discountPercent" />
          <RouterLink class="btn" :to="'/games/' + featured.id">查看游戏</RouterLink>
        </div>
        <CatalogArt class="feature-cover" :url="featured.coverUrl" :alt="featured.name" />
      </div>
      <div class="hero-list">
        <button v-for="(game, i) in home.featured" :key="game.id" type="button" :class="['hero-option', { active: i === selected }]" :aria-pressed="i === selected" @click="selected = i">
          <CatalogArt :url="game.coverUrl" :alt="game.name" /><span class="name">{{ game.name }}</span>
        </button>
      </div>
    </section>
    <section v-else class="panel"><p class="eyebrow">ARCADIA</p><h1>Discover Worlds Beyond.</h1><p class="muted">探索不止一个世界。</p><RouterLink class="btn secondary" to="/browse">浏览游戏</RouterLink></section>
    <section v-for="section in sections" :key="section.title" class="section">
      <div class="section-head"><h2>{{ section.title }}</h2><RouterLink class="textlink" :to="{ path: '/browse', query: section.query }">查看更多 →</RouterLink></div>
      <div v-if="section.items.length" class="card-grid"><GameCard v-for="game in section.items" :key="game.id" :game="game" :state="states[game.id]" /></div>
      <div v-else class="empty muted">暂无{{ section.title }}</div>
    </section>
  </template>
</template>
