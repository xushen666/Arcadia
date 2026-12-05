<!-- AI 辅助生成（S4.3）：收藏与不可购买状态由服务端返回。 -->
<script setup lang="ts">
import { ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { addCart } from '../../api/trade'
import { showNotice } from '../../utils/notify'
import { fetchWishlist, removeWishlist } from '../../api/library'
import { useAuthStore } from '../../stores/auth'
import { useCartStore } from '../../stores/cart'
import { describeRequestError } from '../../api/request'
import type { WishlistItem } from '../../types/library'
import type { PageResult } from '../../types/common'
import CatalogArt from '../../components/store/CatalogArt.vue'
import PriceDisplay from '../../components/store/PriceDisplay.vue'
const auth=useAuthStore(),data=ref<PageResult<WishlistItem>|null>(null),page=ref(1),sortBy=ref('CREATED_AT'),error=ref(''),loading=ref(false),busy=ref(false)
const cart = useCartStore()
let seq=0
async function load(reset=false){if(reset)page.value=1;const n=++seq,token=auth.token;data.value=null;error.value='';loading.value=true;if(!auth.isPlayer){loading.value=false;return}try{const r=await fetchWishlist(page.value,sortBy.value);if(n===seq&&token===auth.token)data.value=r}catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
watch(()=>auth.token,()=>load(true),{immediate:true})
async function add(id:string){const token=auth.token;busy.value=true;try{await addCart(id);if(token===auth.token){cart.refresh();showNotice('已加入购物车','success')}}catch(e){if(token===auth.token)error.value=describeRequestError(e)}finally{busy.value=false}}
async function remove(id:string){const token=auth.token;busy.value=true;try{await removeWishlist(id);if(token===auth.token)await load()}catch(e){if(token===auth.token)error.value=describeRequestError(e)}finally{busy.value=false}}
</script>
<template><div class="titlebar"><h1>愿望单</h1><select v-model="sortBy" class="input" @change="load(true)"><option value="CREATED_AT">收藏时间</option><option value="PRICE">价格</option></select></div><p v-if="error" class="field-message" role="alert">{{error}} <button class="textlink" @click="load()">重试</button></p><div v-if="loading" class="empty">加载中…</div><div v-else-if="!data?.items.length" class="empty">暂无收藏 <RouterLink to="/browse" class="back-link">浏览游戏</RouterLink></div><div v-for="item in data?.items||[]" :key="item.game.id" class="lineitem"><CatalogArt :url="item.game.coverUrl" :alt="item.game.name"/><div class="info"><RouterLink v-if="item.game.status==='ON_SALE'" :to="'/games/'+item.game.id"><h3>{{item.game.name}}</h3></RouterLink><h3 v-else>{{item.game.name}}</h3><PriceDisplay :original-price="item.game.originalPrice" :current-price="item.game.currentPrice" :discount-percent="item.game.discountPercent"/><p v-if="!item.purchasable" class="muted">{{item.unavailableReason==='GAME_ALREADY_OWNED'?'已拥有':'商品不可购买'}}</p></div><button v-if="item.purchasable" class="btn secondary" :disabled="busy" @click="add(item.game.id)">加入购物车</button><button class="btn ghost" :disabled="busy" @click="remove(item.game.id)">取消收藏</button></div><div v-if="data&&data.totalPages>1" class="pager"><button class="btn secondary" :disabled="page<=1" @click="page--;load()">上一页</button>{{page}} / {{data.totalPages}}<button class="btn secondary" :disabled="page>=data.totalPages" @click="page++;load()">下一页</button></div></template>
