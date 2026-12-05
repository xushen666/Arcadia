<!-- AI 辅助生成（S4.2）：真实详情和媒体；交易/收藏按钮等待对应模块，不伪造购买结果。 -->
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { addWishlist } from '../../api/library'
import { useAuthStore } from '../../stores/auth'
import { useRouter } from 'vue-router'
import { showNotice } from '../../utils/notify'
import { fetchGame } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import type { GameDetail } from '../../types/catalog'
import CatalogArt from '../../components/store/CatalogArt.vue'
import PriceDisplay from '../../components/store/PriceDisplay.vue'
const route = useRoute(), game = ref<GameDetail | null>(null)
const auth=useAuthStore(), router=useRouter(), wishBusy=ref(false), wishError=ref('')
async function collect(){ if(!game.value)return;if(!auth.isAuthenticated){await router.push({path:'/login',query:{redirect:route.fullPath}});return}if(!auth.isPlayer)return;const token=auth.token;wishBusy.value=true;wishError.value='';try{await addWishlist(game.value.id);if(token===auth.token)showNotice('已加入愿望单','success')}catch(e){if(token===auth.token)wishError.value=describeRequestError(e)}finally{wishBusy.value=false}}
const selected = ref(0), loading = ref(false), error = ref('')
const previewDialog = ref<HTMLDialogElement | null>(null)
const previewTrigger = ref<HTMLButtonElement | null>(null)
let sequence = 0
const gallery = computed(() => {
  if (!game.value) return []
  return [game.value.heroUrl || game.value.coverUrl, ...game.value.screenshots.map(m => m.url)].filter((x): x is string => Boolean(x))
})
async function load() {
  const current = ++sequence; loading.value = true; error.value = ''; game.value = null; selected.value = 0
  try { const value = await fetchGame(String(route.params.gameId)); if (current === sequence) game.value = value }
  catch (e) { if (current === sequence) error.value = describeRequestError(e) }
  finally { if (current === sequence) loading.value = false }
}
watch(() => route.params.gameId, load, { immediate: true })
</script>
<template>
  <RouterLink class="back-link" to="/browse">返回浏览</RouterLink>
  <div v-if="loading" class="empty" role="status">正在加载游戏…</div>
  <div v-else-if="error" class="empty" role="alert">{{ error }} <button class="btn secondary" @click="load">重试</button></div>
  <template v-else-if="game">
    <h1 class="layout-title">{{ game.name }}</h1>
    <div class="detail-grid">
      <section>
        <button ref="previewTrigger" class="media-launch" :disabled="!gallery.length" aria-label="查看大图" @click="previewDialog?.showModal()"><CatalogArt class="media" :url="gallery[selected]" :alt="game.name" /></button>
        <div class="media-thumbs"><button v-for="(url, i) in gallery" :key="i" :aria-label="'媒体 ' + (i + 1)" :aria-pressed="i === selected" @click="selected = i"><CatalogArt :url="url" :alt="game.name" /></button></div>
        <div class="detail-body"><h2>关于这款游戏</h2><p>{{ game.shortDescription || '暂无简介' }}</p><p v-if="game.description">{{ game.description }}</p>
          <div class="toolbar"><RouterLink v-for="term in game.categories" :key="term.id" class="pill" :to="{ path: '/browse', query: { categoryIds: term.id } }">{{ term.name }}</RouterLink><RouterLink v-for="term in game.tags" :key="term.id" class="pill" :to="{ path: '/browse', query: { tagIds: term.id } }">{{ term.name }}</RouterLink></div>
          <h2>系统要求</h2><div class="panel"><h3>最低配置</h3><p>{{ game.minimumRequirements || '暂无' }}</p><h3>推荐配置</h3><p>{{ game.recommendedRequirements || '暂无' }}</p></div>
        </div>
      </section>
      <aside class="purchase">
        <CatalogArt class="poster" :url="game.coverUrl" :alt="game.name" />
        <PriceDisplay :original-price="game.originalPrice" :current-price="game.currentPrice" :discount-percent="game.discountPercent" />
        <p v-if="game.promotion" class="muted">{{ game.promotion.name }} · {{ new Date(game.promotion.endAt).toLocaleString() }} 截止</p>
        <button class="btn full" disabled>{{ game.currentPrice === '0.00' ? '免费领取' : '立即购买' }}（待 S4.4）</button>
        <button class="btn secondary full" disabled>加入购物车（待 S4.4）</button>
        <button v-if="!auth.isAdmin" class="btn ghost full" :disabled="wishBusy" @click="collect">加入愿望单</button><p v-if="wishError" class="field-message">{{wishError}}</p>
        <div class="facts">
          <div class="fact"><span>开发商</span><span>{{ game.developer || '未提供' }}</span></div>
          <div class="fact"><span>发行商</span><span>{{ game.publisher || '未提供' }}</span></div>
          <div class="fact"><span>发行日期</span><span>{{ game.releaseDate || '未提供' }}</span></div>
          <div class="fact"><span>平台</span><span>{{ game.platforms || '未提供' }}</span></div>
          <div class="fact"><span>语言</span><span>{{ game.languages || '未提供' }}</span></div>
        </div>
      </aside>
    </div>
    <dialog ref="previewDialog" class="catalog-lightbox" aria-label="媒体预览" @click.self="previewDialog?.close()" @close="previewTrigger?.focus()">
      <button class="btn secondary" autofocus @click="previewDialog?.close()">关闭</button><CatalogArt class="media" :url="gallery[selected]" :alt="game.name" />
    </dialog>
  </template>
</template>
