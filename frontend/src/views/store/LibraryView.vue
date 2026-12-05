<!-- AI 辅助生成（S4.3）：仅权益表中的游戏。 -->
<script setup lang="ts">
import { ref, watch, onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchLibrary } from '../../api/library'
import { fetchTaxonomy } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import { useAuthStore } from '../../stores/auth'
import type { LibraryItem } from '../../types/library'
import type { Term } from '../../types/catalog'
import type { PageResult } from '../../types/common'
import CatalogArt from '../../components/store/CatalogArt.vue'
const auth=useAuthStore(), keyword=ref(''), categories=ref<string[]>([]), terms=ref<Term[]>([]), sortBy=ref('ACQUIRED_AT'), page=ref(1)
const result=ref<PageResult<LibraryItem>|null>(null), loading=ref(false), error=ref(''), termError=ref('')
let seq=0
async function load(reset=false){
  if(reset)page.value=1
  const n=++seq, token=auth.token; result.value=null; loading.value=true; error.value=''
  if(!auth.isPlayer){loading.value=false;return}
  try{const data=await fetchLibrary({keyword:keyword.value.trim(),categoryIds:categories.value,page:page.value,sortBy:sortBy.value});if(n===seq&&token===auth.token)result.value=data}
  catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}
}
async function loadTerms(){try{terms.value=await fetchTaxonomy('CATEGORY');termError.value=''}catch(e){termError.value=describeRequestError(e)}}
watch(()=>auth.token,()=>{void load(true)},{immediate:true})
onMounted(loadTerms)
</script>
<template>
  <div class="titlebar"><h1>我的游戏库</h1><span class="muted">{{ result?.total ?? 0 }} 款游戏</span></div>
  <form class="toolbar" @submit.prevent="load(true)"><label>搜索<input v-model="keyword" class="input" placeholder="游戏名称" /></label><label>排序<select v-model="sortBy" class="input"><option value="ACQUIRED_AT">最近获得</option><option value="NAME">名称</option></select></label><button class="btn secondary" type="submit">查询</button></form>
  <div class="toolbar"><label v-for="t in terms" :key="t.id" class="pill"><input v-model="categories" type="checkbox" :value="t.id" /> {{ t.name }}</label><button class="btn secondary" @click="load(true)">应用分类</button></div>
  <p v-if="termError" class="field-message">{{ termError }} <button class="textlink" @click="loadTerms">重试</button></p>
  <div v-if="loading" class="empty">加载中…</div><div v-else-if="error" class="empty" role="alert">{{ error }} <button class="btn secondary" @click="load()">重试</button></div>
  <div v-else-if="!result?.items.length" class="empty">暂无游戏 <RouterLink class="back-link" to="/browse">浏览商城</RouterLink></div>
  <div v-else class="card-grid"><RouterLink v-for="item in result.items" :key="item.game.id" class="game-card" :to="'/library/'+item.game.id"><CatalogArt :url="item.game.coverUrl" :alt="item.game.name" /><h3>{{ item.game.name }}</h3><span class="pill good">已拥有</span><p class="tiny">{{ new Date(item.acquiredAt).toLocaleDateString() }} 获得</p></RouterLink></div>
  <div v-if="result && result.totalPages>1" class="pager"><button class="btn secondary" :disabled="page<=1" @click="page--;load()">上一页</button>{{page}} / {{result.totalPages}}<button class="btn secondary" :disabled="page>=result.totalPages" @click="page++;load()">下一页</button></div>
</template>
