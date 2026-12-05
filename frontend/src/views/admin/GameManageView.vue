<!-- AI 辅助生成（S4.2）：A02 商品管理；通过真实接口筛选、分页、上下架和归档。 -->
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElTable, ElTableColumn, ElPagination, ElButton, ElMessageBox } from 'element-plus'
import { archiveGame, changeGameStatus, fetchAdminGames, fetchTaxonomy } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import { showNotice } from '../../utils/notify'
import type { AdminGameCard, AdminGameQuery, GameStatus, Term } from '../../types/catalog'
import type { PageResult } from '../../types/common'
import CatalogArt from '../../components/store/CatalogArt.vue'
const keyword = ref(''), status = ref<GameStatus | ''>(''), sortBy = ref<NonNullable<AdminGameQuery['sortBy']>>('UPDATED_AT')
const categoryIds = ref<string[]>([]), tagIds = ref<string[]>([]), terms = ref<Term[]>([])
const page = ref(1), pageSize = ref(20), data = ref<PageResult<AdminGameCard> | null>(null)
const loading = ref(false), busy = ref(false), error = ref(''), termError = ref('')
const labels: Record<GameStatus,string> = { DRAFT: '草稿', ON_SALE: '在售', OFF_SALE: '下架', ARCHIVED: '归档' }
let sequence = 0
async function load(reset = false) {
  if (reset) page.value = 1
  const current = ++sequence; loading.value = true; error.value = ''
  try {
    const result = await fetchAdminGames({ keyword: keyword.value.trim() || undefined, status: status.value || undefined, categoryIds: categoryIds.value, tagIds: tagIds.value, sortBy: sortBy.value, page: page.value, pageSize: pageSize.value })
    if (current === sequence) data.value = result
  } catch (e) { if (current === sequence) error.value = describeRequestError(e) }
  finally { if (current === sequence) loading.value = false }
}
async function loadTerms(){try{terms.value = await fetchTaxonomy(); termError.value = ''}catch(e){termError.value = describeRequestError(e)}}
onMounted(() => { void load(); void loadTerms() })
async function change(game: AdminGameCard, target: 'ON_SALE' | 'OFF_SALE' | 'ARCHIVED') {
  try { await ElMessageBox.confirm(target === 'ARCHIVED' ? '归档不可恢复，历史订单、权益及媒体将保留。' : '确认' + (target === 'ON_SALE' ? '上架' : '下架') + '此商品？', game.name, { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }) } catch { return }
  busy.value = true; error.value = ''
  try {
    if (target === 'ARCHIVED') await archiveGame(game.id); else await changeGameStatus(game.id, target)
    showNotice('商品状态已更新', 'success'); await load()
  } catch (e) { error.value = describeRequestError(e) }
  finally { busy.value = false }
}
</script>
<template>
  <div class="titlebar"><div><p class="eyebrow">CATALOG</p><h1>商品管理</h1></div><RouterLink to="/admin/games/new" class="btn">创建游戏</RouterLink></div>
  <form class="filters-row" @submit.prevent="load(true)">
    <label>游戏名称<input v-model="keyword" class="input" placeholder="搜索名称" /></label>
    <label>状态<select v-model="status" class="input"><option value="">全部状态</option><option v-for="(label, key) in labels" :key="key" :value="key">{{ label }}</option></select></label>
    <label>分类<select v-model="categoryIds" multiple class="input"><option v-for="t in terms.filter(x => x.type === 'CATEGORY')" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
    <label>标签<select v-model="tagIds" multiple class="input"><option v-for="t in terms.filter(x => x.type === 'TAG')" :key="t.id" :value="t.id">{{ t.name }}</option></select></label>
    <label>排序<select v-model="sortBy" class="input"><option value="UPDATED_AT">最近更新</option><option value="CREATED_AT">创建时间</option><option value="NAME">名称</option><option value="PRICE">原价</option></select></label>
    <button class="btn secondary" type="submit" :disabled="loading">查询</button>
    <button class="btn ghost" type="button" @click="keyword = ''; status = ''; categoryIds = []; tagIds = []; sortBy = 'UPDATED_AT'; load(true)">重置</button>
  </form>
  <p v-if="termError" class="field-message">{{ termError }} <button class="textlink" @click="loadTerms">重试分类加载</button></p>
  <p v-if="error" class="field-message" role="alert">{{ error }}</p>
  <p v-if="loading" class="muted" role="status">正在加载商品…</p>
  <div class="table-wrap">
    <ElTable :data="data?.items || []" empty-text="暂无商品" row-key="id">
      <ElTableColumn label="游戏" min-width="190"><template #default="{ row }"><div class="catalog-table-game"><CatalogArt class="table-thumb" :url="row.coverUrl" :alt="row.name" /><RouterLink :to="'/admin/games/' + row.id + '/edit'">{{ row.name }}</RouterLink></div></template></ElTableColumn>
      <ElTableColumn label="价格" min-width="130"><template #default="{ row }">¥{{ row.originalPrice }}<div class="tiny">现价 {{ row.currentPrice === null ? '—' : '¥' + row.currentPrice }}</div></template></ElTableColumn>
      <ElTableColumn label="状态" min-width="80"><template #default="{ row }"><span class="pill">{{ labels[row.status as GameStatus] }}</span></template></ElTableColumn>
      <ElTableColumn label="分类" min-width="100"><template #default="{ row }">{{ row.categories.map((t: Term) => t.name).join('、') || '—' }}</template></ElTableColumn>
      <ElTableColumn label="推荐" prop="featuredSort" min-width="75" />
      <ElTableColumn label="操作" min-width="250"><template #default="{ row }">
        <div class="table-actions"><RouterLink :to="'/admin/games/' + row.id + '/edit'">{{ row.status === 'ARCHIVED' ? '查看' : '编辑' }}</RouterLink>
          <ElButton v-if="row.status === 'DRAFT' || row.status === 'OFF_SALE'" link :disabled="busy" @click="change(row as AdminGameCard, 'ON_SALE')">上架</ElButton>
          <ElButton v-if="row.status === 'ON_SALE'" link :disabled="busy" @click="change(row as AdminGameCard, 'OFF_SALE')">下架</ElButton>
          <ElButton v-if="row.status === 'DRAFT' || row.status === 'OFF_SALE'" link type="danger" :disabled="busy" @click="change(row as AdminGameCard, 'ARCHIVED')">归档</ElButton></div>
      </template></ElTableColumn>
    </ElTable>
  </div>
  <div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total || 0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)" /></div>
</template>
