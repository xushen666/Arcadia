<!-- AI 辅助生成（S4.6）：只读浏览/购买日志，不提供客户端上报。 -->
<script setup lang="ts">
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { ElTable,ElTableColumn,ElPagination } from 'element-plus'
import { fetchActivityLogs } from '../../api/operation'
import { describeRequestError } from '../../api/request'
import { useAuthStore } from '../../stores/auth'
import type { ActivityLog,ActivityType } from '../../types/operation'
import type { PageResult } from '../../types/common'
const auth=useAuthStore(),data=ref<PageResult<ActivityLog>|null>(null),loading=ref(false),error=ref(''),page=ref(1),pageSize=ref(20)
const userId=ref(''),gameId=ref(''),actionType=ref<ActivityType|''>(''),start=ref(''),end=ref('')
const route = useRoute()
let seq=0
async function load(reset=false){
 if(reset)page.value=1;const n=++seq,token=auth.token;loading.value=true;error.value=''
 try{const r=await fetchActivityLogs({userId:userId.value.trim()||undefined,gameId:gameId.value.trim()||undefined,actionType:actionType.value||undefined,startAt:start.value?new Date(start.value).toISOString():undefined,endAt:end.value?new Date(end.value).toISOString():undefined,page:page.value,pageSize:pageSize.value,sortBy:'CREATED_AT'});if(n===seq&&token===auth.token)data.value=r}
 catch(e){if(n===seq&&token===auth.token)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}
}
watch(() => [route.query.userId, route.query.actionType], ([routeUserId, routeActionType]) => {
  userId.value = typeof routeUserId === 'string' ? routeUserId : ''
  actionType.value = routeActionType === 'VIEW' || routeActionType === 'PURCHASE' ? routeActionType : ''
  void load(true)
}, { immediate: true })
</script>
<template><div class="titlebar"><div><p class="eyebrow">OPERATION</p><h1>行为日志</h1></div></div>
<form class="filters-row" @submit.prevent="load(true)"><label>用户 ID<input v-model="userId" class="input"/></label><label>游戏 ID<input v-model="gameId" class="input"/></label><label>行为<select v-model="actionType" class="input"><option value="">全部</option><option value="VIEW">浏览</option><option value="PURCHASE">购买</option></select></label><label>开始时间<input v-model="start" class="input" type="datetime-local"/></label><label>结束时间<input v-model="end" class="input" type="datetime-local"/></label><button type="submit" class="btn secondary" :disabled="loading">查询</button><button type="button" class="btn ghost" @click="userId='';gameId='';actionType='';start='';end='';load(true)">重置</button></form>
<p v-if="loading" class="muted">加载中…</p><p v-if="error" class="field-message" role="alert">{{error}}</p><div class="table-wrap"><ElTable :data="data?.items||[]" row-key="id" empty-text="暂无行为日志"><ElTableColumn label="用户" min-width="135"><template #default="{row}">{{row.username||'游客'}}<div v-if="row.userId" class="tiny">ID {{row.userId}}</div></template></ElTableColumn><ElTableColumn label="游戏" min-width="160"><template #default="{row}">{{row.gameName}}<div class="tiny">ID {{row.gameId}}</div></template></ElTableColumn><ElTableColumn label="行为" min-width="90"><template #default="{row}">{{row.actionType==='VIEW'?'浏览':'购买'}}</template></ElTableColumn><ElTableColumn label="关联订单" min-width="180"><template #default="{row}"><RouterLink v-if="row.orderNo" class="textlink" :to="{ path: '/admin/orders', query: { orderNo: row.orderNo } }">{{row.orderNo}}</RouterLink><span v-else>—</span></template></ElTableColumn><ElTableColumn label="行为时间" min-width="170"><template #default="{row}">{{new Date(row.createdAt).toLocaleString()}}</template></ElTableColumn></ElTable></div>
<div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total||0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)"/></div></template>
