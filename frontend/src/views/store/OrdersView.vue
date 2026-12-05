<!-- AI 辅助生成（S4.4）：个人订单列表。 -->
<script setup lang="ts">
import { ref,watch } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/auth'
import { fetchOrders } from '../../api/trade'
import { describeRequestError } from '../../api/request'
import type { OrderSummary,OrderStatus } from '../../types/trade'
import type { PageResult } from '../../types/common'
const auth=useAuthStore(),data=ref<PageResult<OrderSummary>|null>(null),status=ref<OrderStatus|''>(''),no=ref(''),start=ref(''),end=ref(''),page=ref(1),error=ref(''),loading=ref(false)
let seq=0
const labels={PENDING:'待支付',COMPLETED:'已完成',CANCELLED:'已取消'}
async function load(reset=false){if(reset)page.value=1;const n=++seq,token=auth.token;data.value=null;error.value='';loading.value=true;if(!auth.isPlayer){loading.value=false;return}try{const r=await fetchOrders({status:status.value||undefined,orderNo:no.value.trim()||undefined,startAt:start.value?new Date(start.value).toISOString():undefined,endAt:end.value?new Date(end.value).toISOString():undefined,page:page.value});if(n===seq&&token===auth.token)data.value=r}catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
watch(()=>auth.token,()=>load(true),{immediate:true})
</script>
<template><h1 class="layout-title">我的订单</h1><form class="filters-row" @submit.prevent="load(true)"><label>订单号<input v-model="no" class="input"/></label><label>状态<select v-model="status" class="input"><option value="">全部</option><option v-for="(label,key) in labels" :key="key" :value="key">{{label}}</option></select></label><label>开始<input v-model="start" type="datetime-local" class="input"/></label><label>结束<input v-model="end" type="datetime-local" class="input"/></label><button class="btn secondary" type="submit">查询</button></form><p v-if="error" class="field-message">{{error}}</p><div v-if="loading" class="empty">加载中…</div><div v-else-if="!data?.items.length" class="empty">暂无订单</div><div v-for="o in data?.items||[]" :key="o.orderNo" class="panel section"><div class="section-head"><span>{{new Date(o.createdAt).toLocaleString()}}</span><span class="pill">{{labels[o.status]}}</span></div><h3>{{o.orderNo}}</h3><p class="muted">支付期限 {{new Date(o.expiresAt).toLocaleString()}}</p><div class="toolbar"><span>{{o.itemCount}} 款游戏 · ¥{{o.totalAmount}}</span><RouterLink class="btn secondary" :to="'/orders/'+o.orderNo">{{o.payable?'前往支付':'查看详情'}}</RouterLink></div></div><div v-if="data&&data.totalPages>1" class="pager"><button class="btn secondary" :disabled="page<=1" @click="page--;load()">上一页</button>{{page}} / {{data.totalPages}}<button class="btn secondary" :disabled="page>=data.totalPages" @click="page++;load()">下一页</button></div></template>
