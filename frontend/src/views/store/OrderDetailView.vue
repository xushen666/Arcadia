<!-- AI 辅助生成（S4.4）：模拟支付响应丢失时始终查询原订单，不自动重试支付。 -->
<script setup lang="ts">
import { ref,watch } from 'vue'
import { useRoute,RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/auth'
import { useCartStore } from '../../stores/cart'
import { fetchOrder,payOrder,cancelOrder,describePurchaseError } from '../../api/trade'
import { describeRequestError,extractApiError } from '../../api/request'
import type { OrderDetail } from '../../types/trade'
const route=useRoute(),auth=useAuthStore(),order=ref<OrderDetail|null>(null),error=ref(''),busy=ref(false),loading=ref(false),unknown=ref(false)
const cart = useCartStore()
let seq=0
const labels={PENDING:'待支付',COMPLETED:'已完成',CANCELLED:'已取消'}
async function load(){const n=++seq,token=auth.token,no=String(route.params.orderNo);loading.value=true;error.value='';order.value=null;if(!auth.isPlayer){loading.value=false;return}try{const r=await fetchOrder(no);if(n===seq&&token===auth.token){order.value=r;unknown.value=false}}catch(e){if(n===seq&&token===auth.token){error.value=describeRequestError(e);unknown.value=true}}finally{if(n===seq)loading.value=false}}
watch(()=>[route.params.orderNo,auth.token],load,{immediate:true})
async function act(kind:'pay'|'cancel'){
 if(!order.value||busy.value||unknown.value)return
 const no=order.value.orderNo,token=auth.token;busy.value=true;error.value=''
 try{if(kind==='pay')await payOrder(no);else await cancelOrder(no);if(token===auth.token&&no===String(route.params.orderNo))await load()}
 catch(e){if(token===auth.token&&no===String(route.params.orderNo)){const info=extractApiError(e);const message=describePurchaseError(e,order.value?.items);await load();if(unknown.value)error.value='操作结果暂无法确认，请重新查询原订单。 '+error.value;else if(order.value?.status!=='COMPLETED')error.value=message+(info.code==='ORDER_EXPIRED'?'，请重新结算。':'')}}
 finally{if(kind==='pay'&&token===auth.token)cart.refresh();busy.value=false}
}
</script>
<template><RouterLink to="/orders" class="back-link">返回订单列表</RouterLink><h1 class="layout-title">订单详情</h1><p v-if="error" class="field-message" role="alert">{{error}}</p><div v-if="loading" class="empty">正在查询原订单…</div><div v-else-if="!order" class="empty"><p>{{unknown?'订单结果暂无法确认':'暂无订单'}}</p><button class="btn secondary" @click="load">重新查询</button></div><template v-else><div class="panel"><div class="section-head"><h3>{{order.orderNo}}</h3><span class="pill">{{labels[order.status]}}</span></div><p class="muted">创建时间 {{new Date(order.createdAt).toLocaleString()}} · 支付期限 {{new Date(order.expiresAt).toLocaleString()}}</p><div v-for="item in order.items" :key="item.gameId" class="lineitem"><div class="info"><h3>{{item.gameName}}</h3><p class="muted">原价 ¥{{item.originalPrice}}</p></div><strong>¥{{item.finalPrice}}</strong></div><div class="fact"><span>锁定金额</span><strong>¥{{order.totalAmount}}</strong></div><template v-if="order.status==='COMPLETED'"><p>支付流水：{{order.payment?.paymentNo}}</p><p>方式：{{order.payment?.paymentMethod==='FREE_CLAIM'?'免费领取':'模拟支付'}}</p><RouterLink class="btn" to="/library">前往游戏库</RouterLink></template><template v-else-if="order.status==='PENDING'"><p v-if="!order.payable" class="muted">当前不可支付，请取消或重新结算。</p><div class="toolbar"><button class="btn" :disabled="busy||!order.payable||unknown" @click="act('pay')">{{order.totalAmount==='0.00'?'确认免费领取':'模拟支付'}}</button><button class="btn secondary" :disabled="busy||unknown" @click="act('cancel')">取消订单</button><button class="btn ghost" :disabled="busy" @click="load">刷新状态</button></div></template></div></template></template>
