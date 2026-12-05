<!-- AI 辅助生成（S4.3）：不请求公开详情，不提供安装包或购买入口。 -->
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useRoute, RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/auth'
import { fetchLibraryDetail } from '../../api/library'
import { describeRequestError } from '../../api/request'
import type { LibraryDetail } from '../../types/library'
import CatalogArt from '../../components/store/CatalogArt.vue'
const route=useRoute(), auth=useAuthStore(), detail=ref<LibraryDetail|null>(null), loading=ref(false), error=ref(''), selected=ref(0)
const gallery=computed(()=>detail.value?[detail.value.heroUrl||detail.value.game.coverUrl,...detail.value.screenshots.map(s=>s.url)].filter((x):x is string=>!!x):[])
let seq=0
async function load(){const n=++seq,token=auth.token;detail.value=null;selected.value=0;error.value='';loading.value=true;if(!auth.isPlayer){loading.value=false;return}try{const d=await fetchLibraryDetail(String(route.params.gameId));if(n===seq&&token===auth.token)detail.value=d}catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
watch(()=>[route.params.gameId,auth.token],load,{immediate:true})
</script>
<template>
  <RouterLink to="/library" class="back-link">返回游戏库</RouterLink>
  <div v-if="loading" class="empty">加载中…</div><div v-else-if="error" class="empty" role="alert">{{error}} <button class="btn secondary" @click="load">重试</button></div>
  <template v-else-if="detail"><h1 class="layout-title">{{detail.game.name}}</h1><div class="detail-grid"><section><CatalogArt class="media" :url="gallery[selected]" :alt="detail.game.name" /><div class="media-thumbs"><button v-for="(url,i) in gallery" :key="i" @click="selected=i"><CatalogArt :url="url" :alt="detail.game.name" /></button></div><div class="detail-body"><h2>关于游戏</h2><p>{{detail.shortDescription}}</p><p>{{detail.description}}</p><div class="toolbar"><span v-for="t in [...detail.categories,...detail.tags]" :key="t.id" class="pill">{{t.name}}</span></div><h2>配置要求</h2><h3>最低</h3><p>{{detail.minimumRequirements||'暂无'}}</p><h3>推荐</h3><p>{{detail.recommendedRequirements||'暂无'}}</p></div></section><aside class="purchase"><CatalogArt class="poster" :url="detail.game.coverUrl" :alt="detail.game.name"/><span class="pill good">已拥有</span><p>获得时间：{{new Date(detail.acquiredAt).toLocaleString()}}</p><p v-if="detail.game.status!=='ON_SALE'" class="muted">商品已不在售，已有权益保留。</p><div class="facts"><div class="fact"><span>开发商</span><span>{{detail.developer||'—'}}</span></div><div class="fact"><span>发行商</span><span>{{detail.publisher||'—'}}</span></div><div class="fact"><span>平台</span><span>{{detail.platforms||'—'}}</span></div><div class="fact"><span>语言</span><span>{{detail.languages||'—'}}</span></div></div><p class="muted">Arcadia 为数字商城模拟项目，不提供真实下载。</p></aside></div></template>
</template>
