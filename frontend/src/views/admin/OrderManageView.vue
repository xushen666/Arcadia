<!-- AI 辅助生成（S4.4）：后台只读订单管理与邮件摘要。 -->
<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElTable,ElTableColumn,ElPagination,ElDrawer,ElButton } from 'element-plus'
import { fetchAdminOrders,fetchAdminOrder } from '../../api/trade'
import { describeRequestError } from '../../api/request'
import type { AdminOrderSummary,AdminOrderDetail,OrderStatus } from '../../types/trade'
import type { PageResult } from '../../types/common'
const data=ref<PageResult<AdminOrderSummary>|null>(null),detail=ref<AdminOrderDetail|null>(null),drawer=ref(false),error=ref(''),detailError=ref(''),loading=ref(false),page=ref(1),pageSize=ref(20)
const status=ref<OrderStatus|''>(''),no=ref(''),userId=ref(''),start=ref(''),end=ref(''),sortBy=ref('CREATED_AT')
const labels={PENDING:'待支付',COMPLETED:'已完成',CANCELLED:'已取消'}
const route = useRoute()
let seq=0,ds=0
async function load(reset=false){if(reset)page.value=1;const n=++seq;loading.value=true;error.value='';try{const r=await fetchAdminOrders({status:status.value||undefined,orderNo:no.value.trim()||undefined,userId:userId.value.trim()||undefined,startAt:start.value?new Date(start.value).toISOString():undefined,endAt:end.value?new Date(end.value).toISOString():undefined,sortBy:sortBy.value,page:page.value,pageSize:pageSize.value});if(n===seq)data.value=r}catch(e){if(n===seq)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
async function open(orderNo:string){const n=++ds;drawer.value=true;detail.value=null;detailError.value='';try{const d=await fetchAdminOrder(orderNo);if(n===ds)detail.value=d}catch(e){if(n===ds)detailError.value=describeRequestError(e)}}
watch(() => [route.query.userId, route.query.orderNo], ([routeUserId, routeOrderNo]) => {
  userId.value = typeof routeUserId === 'string' ? routeUserId : ''
  no.value = typeof routeOrderNo === 'string' ? routeOrderNo : ''
  void load(true)
  if (no.value) {
    void open(no.value)
  } else {
    ds++
    drawer.value = false
  }
}, { immediate: true })
</script>
<template><div class="titlebar"><h1>订单管理</h1></div><form class="filters-row" @submit.prevent="load(true)"><label>订单号<input v-model="no" class="input"/></label><label>用户 ID<input v-model="userId" class="input"/></label><label>状态<select v-model="status" class="input"><option value="">全部</option><option v-for="(label,key) in labels" :key="key" :value="key">{{label}}</option></select></label><label>开始<input v-model="start" type="datetime-local" class="input"/></label><label>结束<input v-model="end" type="datetime-local" class="input"/></label><label>排序<select v-model="sortBy" class="input"><option value="CREATED_AT">创建时间</option><option value="COMPLETED_AT">完成时间</option><option value="TOTAL_AMOUNT">金额</option></select></label><button class="btn secondary" :disabled="loading" type="submit">查询</button></form><p v-if="error" class="field-message">{{error}}</p><div class="table-wrap"><ElTable :data="data?.items||[]" row-key="orderNo" empty-text="暂无订单"><ElTableColumn prop="orderNo" label="订单号" min-width="220"/><ElTableColumn label="客户" min-width="120"><template #default="{row}">{{row.customer.username}}</template></ElTableColumn><ElTableColumn prop="totalAmount" label="模拟金额" min-width="100"/><ElTableColumn label="状态" min-width="100"><template #default="{row}">{{labels[row.status as OrderStatus]}}</template></ElTableColumn><ElTableColumn prop="createdAt" label="创建时间" min-width="180"/><ElTableColumn label="操作"><template #default="{row}"><ElButton link @click="open(row.orderNo)">详情</ElButton></template></ElTableColumn></ElTable></div><div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total||0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)"/></div><ElDrawer v-model="drawer" title="订单详情" size="min(560px, 94vw)"><p v-if="detailError" class="field-message">{{detailError}}</p><template v-if="detail"><h3>{{detail.orderNo}}</h3><p>{{detail.customer.username}} · {{labels[detail.status]}}</p><div v-for="item in detail.items" :key="item.gameId" class="fact"><span>{{item.gameName}}</span><span>¥{{item.finalPrice}}</span></div><div class="fact"><span>合计</span><span>¥{{detail.totalAmount}}</span></div><p>流水：{{detail.payment?.paymentNo||'—'}}</p><p>确认邮件：{{detail.emailTask?.status||'—'}}</p></template><p v-else-if="!detailError">加载中…</p></ElDrawer></template>
