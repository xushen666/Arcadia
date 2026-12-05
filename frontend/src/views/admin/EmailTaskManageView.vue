<!-- AI 辅助生成（S4.5）：A10，邮件列表/详情与失败任务重新安排，不声称已送达。 -->
<script setup lang="ts">
import { ref,onMounted } from 'vue'
import { ElTable,ElTableColumn,ElPagination,ElDrawer,ElButton,ElMessageBox } from 'element-plus'
import { fetchEmailTask,fetchEmailTasks,retryEmailTask } from '../../api/notification'
import { describeRequestError } from '../../api/request'
import { showNotice } from '../../utils/notify'
import type { EmailTask,EmailTaskDetail,EmailStatus } from '../../types/notification'
import type { PageResult } from '../../types/common'
const data=ref<PageResult<EmailTask>|null>(null),detail=ref<EmailTaskDetail|null>(null),drawer=ref(false),error=ref(''),detailError=ref(''),loading=ref(false),busy=ref(false),page=ref(1),pageSize=ref(20)
const orderNo=ref(''),status=ref<EmailStatus|''>(''),start=ref(''),end=ref(''),sortBy=ref('CREATED_AT')
const labels:Record<EmailStatus,string>={PENDING:'待发送',SENDING:'发送中',SENT:'SMTP 已接受',FAILED:'发送失败'}
let seq=0,ds=0
async function load(reset=false){if(reset)page.value=1;const n=++seq;loading.value=true;error.value='';try{const r=await fetchEmailTasks({orderNo:orderNo.value.trim()||undefined,status:status.value||undefined,startAt:start.value?new Date(start.value).toISOString():undefined,endAt:end.value?new Date(end.value).toISOString():undefined,sortBy:sortBy.value,page:page.value,pageSize:pageSize.value});if(n===seq)data.value=r}catch(e){if(n===seq)error.value=describeRequestError(e)}finally{if(n===seq)loading.value=false}}
async function open(id:string){const n=++ds;drawer.value=true;detail.value=null;detailError.value='';try{const d=await fetchEmailTask(id);if(n===ds)detail.value=d}catch(e){if(n===ds)detailError.value=describeRequestError(e)}}
async function retry(task:EmailTask){try{await ElMessageBox.confirm('将原失败任务安排一个新的有限重试周期，保留原收件人和购买内容。','安排重发',{type:'warning'})}catch{return}
  busy.value=true;error.value='';try{await retryEmailTask(task.id);showNotice('已安排重发，等待后台处理','success');await load();if(detail.value?.id===task.id)await open(task.id)}catch(e){error.value=describeRequestError(e);if(drawer.value)detailError.value=error.value}finally{busy.value=false}}
const format=(v:string|null)=>v?new Date(v).toLocaleString():'—'
onMounted(()=>load())
</script>
<template>
  <div class="titlebar"><div><p class="eyebrow">NOTIFICATION</p><h1>邮件任务</h1></div><button class="btn secondary" :disabled="loading" @click="load()">刷新</button></div>
  <p class="muted">购买完成后登记确认邮件。SMTP 已接受不表示邮件已经送达收件箱。</p>
  <form class="filters-row" @submit.prevent="load(true)"><label>订单号<input v-model="orderNo" class="input"/></label><label>状态<select v-model="status" class="input"><option value="">全部</option><option v-for="(label,key) in labels" :key="key" :value="key">{{label}}</option></select></label><label>开始<input v-model="start" type="datetime-local" class="input"/></label><label>结束<input v-model="end" type="datetime-local" class="input"/></label><label>排序<select v-model="sortBy" class="input"><option value="CREATED_AT">创建时间</option><option value="UPDATED_AT">更新时间</option></select></label><button class="btn secondary" type="submit" :disabled="loading">查询</button></form>
  <p v-if="error" class="field-message" role="alert">{{error}}</p><p v-if="loading" class="muted">加载中…</p>
  <div class="table-wrap"><ElTable :data="data?.items||[]" row-key="id" empty-text="暂无邮件任务"><ElTableColumn prop="orderNo" label="订单号" min-width="190"/><ElTableColumn prop="recipient" label="收件人快照" min-width="180"/><ElTableColumn label="状态" min-width="120"><template #default="{row}">{{labels[row.status as EmailStatus]}}</template></ElTableColumn><ElTableColumn prop="retryCount" label="已领取重试" min-width="100"/><ElTableColumn label="下次处理" min-width="150"><template #default="{row}">{{format(row.nextRetryAt)}}</template></ElTableColumn><ElTableColumn label="操作" min-width="130"><template #default="{row}"><ElButton link @click="open(row.id)">详情</ElButton><ElButton v-if="row.status==='FAILED'" link :disabled="busy" @click="retry(row as EmailTask)">安排重发</ElButton></template></ElTableColumn></ElTable></div>
  <div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total||0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)"/></div>
  <ElDrawer v-model="drawer" title="购买确认邮件" size="min(560px,94vw)"><p v-if="detailError" class="field-message">{{detailError}}</p><template v-if="detail"><h3>{{detail.orderNo}}</h3><div class="facts"><div class="fact"><span>收件人</span><span>{{detail.recipient}}</span></div><div class="fact"><span>状态</span><span>{{labels[detail.status]}}</span></div><div class="fact"><span>自动重试次数</span><span>{{detail.retryCount}} / 3</span></div><div class="fact"><span>下次处理</span><span>{{format(detail.nextRetryAt)}}</span></div><div class="fact"><span>SMTP 接受时间</span><span>{{format(detail.sentAt)}}</span></div><div class="fact"><span>最近脱敏错误</span><span>{{detail.lastError||'—'}}</span></div></div><h3 class="section">内容快照</h3><p v-for="(name,i) in detail.content.gameNames" :key="i">{{name}}</p><p>模拟成交额：¥{{detail.content.totalAmount}}</p><p>购买时间：{{format(detail.content.purchasedAt)}}</p><button v-if="detail.status==='FAILED'" class="btn" :disabled="busy" @click="retry(detail)">安排重发</button></template><p v-else-if="!detailError">正在读取…</p></ElDrawer>
</template>
