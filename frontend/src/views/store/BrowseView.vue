<!-- AI 辅助生成（S4.2）：真实搜索、分类 OR/标签 AND、价格与分页。 -->
<script setup lang="ts">
import { computed,onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useGameStates } from '../../composables/useGameStates'
import { fetchGames, fetchTaxonomy } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import GameCard from '../../components/store/GameCard.vue'
import type { GameCard as Game, GameQuery, Term } from '../../types/catalog'
import type { PageResult } from '../../types/common'
const route = useRoute(), router = useRouter()
const terms = ref<Term[]>([]), data = ref<PageResult<Game> | null>(null)
const {states}=useGameStates(computed(()=>data.value?.items.map(g=>g.id)||[]))
const keyword = ref(''), categoryIds = ref<string[]>([]), tagIds = ref<string[]>([])
const minPrice = ref(''), maxPrice = ref(''), discountOnly = ref(false), freeOnly = ref(false)
const sortBy = ref<NonNullable<GameQuery['sortBy']>>('RELEASE_DATE'), page = ref(1), pageSize = ref(20)
const loading = ref(false), error = ref(''), termError = ref('')
let sequence = 0
const strings = (v: unknown): string[] => Array.isArray(v) ? v.filter((x): x is string => typeof x === 'string') : typeof v === 'string' ? [v] : []
const single = (v: unknown) => typeof v === 'string' ? v : ''
const money = (v: string) => {
  if (!v.trim()) return undefined
  if (!/^(0|[1-9][0-9]{0,9})(\.[0-9]{1,2})?$/.test(v)) throw new Error('请输入合法的非负金额，最多两位小数')
  const [whole, fraction = ''] = v.split('.')
  return whole + '.' + fraction.padEnd(2, '0')
}
function sync() {
  keyword.value = single(route.query.keyword); categoryIds.value = strings(route.query.categoryIds); tagIds.value = strings(route.query.tagIds)
  minPrice.value = single(route.query.minPrice); maxPrice.value = single(route.query.maxPrice)
  discountOnly.value = route.query.discountOnly === 'true'; freeOnly.value = route.query.freeOnly === 'true'
  const sort = single(route.query.sortBy)
  sortBy.value = sort === 'PRICE' || sort === 'SALES' || sort === 'NAME' ? sort : 'RELEASE_DATE'
  const p = Number(single(route.query.page) || 1), s = Number(single(route.query.pageSize) || 20)
  page.value = Number.isInteger(p) && p > 0 && p <= 10000 ? p : 1
  pageSize.value = Number.isInteger(s) && s > 0 && s <= 100 ? s : 20
}
async function load() {
  const current = ++sequence; loading.value = true; error.value = ''; data.value = null
  try {
    const result = await fetchGames({ keyword: keyword.value.trim() || undefined, categoryIds: categoryIds.value, tagIds: tagIds.value, minPrice: money(minPrice.value), maxPrice: money(maxPrice.value), discountOnly: discountOnly.value, freeOnly: freeOnly.value, sortBy: sortBy.value, page: page.value, pageSize: pageSize.value })
    if (current === sequence) data.value = result
  } catch (e) { if (current === sequence) error.value = describeRequestError(e) }
  finally { if (current === sequence) loading.value = false }
}
async function loadTerms(){ try { terms.value = await fetchTaxonomy(); termError.value = '' } catch(e){termError.value = describeRequestError(e)} }
watch(() => route.query, () => { sync(); void load() }, { immediate: true })
onMounted(loadTerms)
function apply(p = 1) {
  const query = { keyword: keyword.value.trim() || undefined, categoryIds: categoryIds.value.length ? categoryIds.value : undefined, tagIds: tagIds.value.length ? tagIds.value : undefined,
    minPrice: minPrice.value || undefined, maxPrice: maxPrice.value || undefined, discountOnly: discountOnly.value ? 'true' : undefined, freeOnly: freeOnly.value ? 'true' : undefined,
    sortBy: sortBy.value, page: String(p), pageSize: String(pageSize.value) }
  void router.push({ path: '/browse', query })
}
</script>
<template>
  <div class="titlebar"><h1>浏览游戏</h1><span class="muted">{{ data?.total ?? 0 }} 款游戏</span></div>
  <div class="layout">
    <section>
      <div class="toolbar">
        <form class="search" @submit.prevent="apply()"><input v-model="keyword" placeholder="搜索游戏" aria-label="游戏名称" /><button class="textlink" type="submit">搜索</button></form>
        <label>排序 <select v-model="sortBy" class="input" @change="apply()"><option value="RELEASE_DATE">发行日期</option><option value="PRICE">价格由低到高</option><option value="SALES">销量</option><option value="NAME">名称</option></select></label>
      </div>
      <div v-if="loading" class="empty" role="status">正在加载…</div>
      <div v-else-if="error" class="empty" role="alert">{{ error }} <button class="btn secondary" @click="load">重试</button></div>
      <div v-else-if="!data?.items.length" class="empty muted">没有符合条件的游戏</div>
      <div v-else class="card-grid browse-grid"><GameCard v-for="game in data.items" :key="game.id" :game="game" :state="states[game.id]" /></div>
      <div v-if="data && data.totalPages > 1" class="pager">
        <button class="btn secondary" :disabled="page <= 1" @click="apply(page - 1)">上一页</button><span>{{ page }} / {{ data.totalPages }}</span>
        <button class="btn secondary" :disabled="page >= data.totalPages" @click="apply(page + 1)">下一页</button>
      </div>
    </section>
    <aside class="filters">
      <div class="section-head"><h3>筛选</h3><button class="textlink" @click="router.push('/browse')">清空</button></div>
      <p v-if="termError" class="field-message">{{ termError }} <button class="textlink" @click="loadTerms">重试</button></p>
      <div class="filtergroup"><h3>分类</h3><label v-for="term in terms.filter(t => t.type === 'CATEGORY')" :key="term.id"><input v-model="categoryIds" type="checkbox" :value="term.id" />{{ term.name }}</label></div>
      <div class="filtergroup"><h3>标签</h3><label v-for="term in terms.filter(t => t.type === 'TAG')" :key="term.id"><input v-model="tagIds" type="checkbox" :value="term.id" />{{ term.name }}</label></div>
      <div class="filtergroup"><h3>价格</h3><label>最低价<input v-model="minPrice" class="input" inputmode="decimal" placeholder="0.00" /></label><label>最高价<input v-model="maxPrice" class="input" inputmode="decimal" placeholder="不限" /></label>
        <label><input v-model="discountOnly" type="checkbox" />仅特惠</label><label><input v-model="freeOnly" type="checkbox" />仅免费</label>
      </div>
      <button class="btn full" @click="apply()">应用筛选</button>
    </aside>
  </div>
</template>
