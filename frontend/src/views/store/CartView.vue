<!-- AI 辅助生成（S4.4）：可购买项选择与服务端报价；本页不计算成交价。 -->
<script setup lang="ts">
import { ref,watch,computed } from 'vue'
import { useRouter,RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/auth'
import { useCartStore } from '../../stores/cart'
import { removeCart,clearCart } from '../../api/trade'
import { describeRequestError } from '../../api/request'
import type { CartResult } from '../../types/trade'
import CatalogArt from '../../components/store/CatalogArt.vue'
import PriceDisplay from '../../components/store/PriceDisplay.vue'
const auth=useAuthStore(),router=useRouter(),data=ref<CartResult|null>(null),selected=ref<string[]>([]),error=ref(''),loading=ref(false),busy=ref(false)
const cart = useCartStore()
let seq=0
async function load(){const n=++seq,token=auth.token;data.value=null;selected.value=[];error.value='';loading.value=true;if(!auth.isPlayer){loading.value=false;return}try{const d=await cart.load();if(d&&n===seq&&token===auth.token){data.value=d;selected.value=d.items.filter(i=>i.purchasable).map(i=>i.game.id)}}catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
watch(()=>auth.token,load,{immediate:true})
async function remove(id?:string){const token=auth.token;busy.value=true;try{if(id)await removeCart(id);else await clearCart();if(token===auth.token)await load()}catch(e){if(token===auth.token)error.value=describeRequestError(e)}finally{busy.value=false}}
const selectedTotal=computed(()=>{let cents=0n;for(const item of data.value?.items||[])if(item.purchasable&&selected.value.includes(item.game.id))cents+=BigInt((item.game.currentPrice||'0.00').replace('.',''));return String(cents/100n)+'.'+String(cents%100n).padStart(2,'0')})
function checkout(){if(selected.value.length&&selected.value.length<=50)void router.push({path:'/checkout',query:{gameIds:selected.value}})}
</script>
<template><div class="titlebar"><h1>我的购物车</h1><button class="btn ghost" :disabled="busy||!data?.items.length" @click="remove()">清空购物车</button></div><p v-if="error" class="field-message" role="alert">{{error}} <button class="textlink" @click="load">重试</button></p><div v-if="loading" class="empty">正在加载…</div><div v-else-if="!data?.items.length" class="empty">购物车为空 <RouterLink to="/browse" class="back-link">浏览游戏</RouterLink></div><div v-else class="split"><section><div v-for="item in data.items" :key="item.game.id" class="lineitem"><input v-model="selected" type="checkbox" :value="item.game.id" :disabled="!item.purchasable" :aria-label="'选择 '+item.game.name"/><CatalogArt :url="item.game.coverUrl" :alt="item.game.name"/><div class="info"><h3>{{item.game.name}}</h3><PriceDisplay :original-price="item.game.originalPrice" :current-price="item.game.currentPrice" :discount-percent="item.game.discountPercent"/><p v-if="!item.purchasable" class="muted">{{item.unavailableReason==='GAME_ALREADY_OWNED'?'已拥有':'商品不可购买'}}</p></div><button class="btn ghost" :disabled="busy" @click="remove(item.game.id)">移除</button></div></section><aside class="panel summary"><h2>订单摘要</h2><div class="fact"><span>已选游戏</span><span>{{selected.length}}</span></div><div class="fact"><span>预估合计</span><span>¥{{selectedTotal}}</span></div><p class="muted">最终价格以结算报价为准。</p><button class="btn full" :disabled="busy||!selected.length||selected.length>50" @click="checkout">前往结算</button><p v-if="selected.length>50" class="field-message">单次最多 50 款游戏。</p></aside></div></template>
