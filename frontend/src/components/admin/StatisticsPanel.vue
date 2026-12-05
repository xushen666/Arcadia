<!-- AI 辅助生成（S4.6）：总览与综合报表共享日期、时区和图表口径。 -->
<script setup lang="ts">
import { computed,ref,onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import { ElTable,ElTableColumn } from 'element-plus'
import { fetchOverview,fetchSalesReport,fetchBrowseReport } from '../../api/operation'
import { describeRequestError } from '../../api/request'
import { useAuthStore } from '../../stores/auth'
import type { Overview,SalesReport,BrowseReport,ReportQuery } from '../../types/operation'
import SalesChart from './SalesChart.vue'
const props=defineProps<{full:boolean}>()
const auth=useAuthStore(),start=ref(''),end=ref(''),timezone=ref('Asia/Shanghai'),limit=ref(10)
const overview=ref<Overview|null>(null),sales=ref<SalesReport|null>(null),browse=ref<BrowseReport|null>(null)
const error=ref(''),loading=ref(false)
let sequence=0
const metrics=computed(()=>overview.value?[
 {label:'当前玩家数',value:String(overview.value.registeredPlayers)},
 {label:'当前在售游戏',value:String(overview.value.onSaleGames)},
 {label:'模拟成交额（期间）',value:'¥'+overview.value.simulatedRevenue},
 {label:'成交订单数（期间）',value:String(overview.value.completedOrders)},
 {label:'授权销量（期间）',value:String(overview.value.gamesSold)}
]:[])
async function load(){
 const n=++sequence,token=auth.token;loading.value=true;error.value='';overview.value=null;sales.value=null;browse.value=null
 try{
   const input:Omit<ReportQuery,'limit'>={startDate:start.value||undefined,endDate:end.value||undefined,timezone:timezone.value.trim()||undefined}
   const o=await fetchOverview(input)
   // 使用总览返回的明确自然日边界，避免默认时间在跨午夜请求间漂移。
   const query:ReportQuery={...o.range,limit:limit.value}
   const [s,b]=await Promise.all([fetchSalesReport(query),props.full?fetchBrowseReport(query):Promise.resolve(null)])
   if(n===sequence&&token===auth.token){overview.value=o;sales.value=s;browse.value=b}
 }catch(e){if(n===sequence&&token===auth.token)error.value=describeRequestError(e)}
 finally{if(n===sequence)loading.value=false}
}
function reset(){start.value='';end.value='';timezone.value='Asia/Shanghai';limit.value=10;void load()}
onMounted(load)
</script>
<template>
  <div class="titlebar"><div><p class="eyebrow">OPERATION</p><h1>{{full?'统计报表':'运营总览'}}</h1></div><RouterLink v-if="!full" class="btn secondary" to="/admin/reports">查看完整报表</RouterLink></div>
  <form class="filters-row" @submit.prevent="load">
    <label>开始日期（含）<input v-model="start" type="date" class="input"/></label><label>结束日期（不含）<input v-model="end" type="date" class="input"/></label>
    <label>报表时区（IANA）<input v-model="timezone" class="input" placeholder="Asia/Shanghai"/></label><label v-if="full">排行数量<input v-model.number="limit" type="number" min="1" max="50" class="input"/></label>
    <button class="btn secondary" type="submit" :disabled="loading">查询</button><button type="button" class="btn ghost" @click="reset">最近 7 日</button>
  </form>
  <p class="muted">成交额为模拟成交金额；零元领取计入销量和成交订单数。玩家数及在售商品数为当前全量。</p>
  <div v-if="loading" class="empty" role="status">正在查询统计…</div>
  <div v-else-if="error" class="empty" role="alert">{{error}} <button class="btn secondary" @click="load">重试</button></div>
  <template v-else-if="overview&&sales">
    <p class="tiny">{{overview.range.startDate}} ～ {{overview.range.endDate}}（不含结束日） · {{overview.range.timezone}}</p>
    <div class="metrics"><div v-for="m in metrics" :key="m.label" class="metric"><p>{{m.label}}</p><strong>{{m.value}}</strong></div></div>
    <div class="chart-grid"><section class="panel"><h2>销售趋势</h2><p class="tiny">授权销量 · 按报表时区自然日</p><SalesChart kind="line" metric="销量" :labels="sales.trend.map(x=>x.date.slice(5))" :values="sales.trend.map(x=>x.gamesSold)"/></section><section class="panel"><h2>游戏销量排行</h2><SalesChart kind="bar" metric="销量" :labels="sales.gameRanking.map(x=>x.gameName)" :values="sales.gameRanking.map(x=>x.gamesSold)"/></section></div>
    <section v-if="!full" class="panel"><h2>游戏销量明细</h2><ElTable :data="sales.gameRanking" empty-text="暂无成交"><ElTableColumn prop="gameName" label="游戏" min-width="150"/><ElTableColumn prop="gamesSold" label="授权销量" min-width="90"/><ElTableColumn prop="simulatedRevenue" label="模拟成交额（CNY）" min-width="150"/></ElTable></section>
    <template v-if="full"><section class="panel section"><h2>模拟成交额趋势</h2><SalesChart kind="line" metric="CNY" :labels="sales.trend.map(x=>x.date.slice(5))" :values="sales.trend.map(x=>Number(x.simulatedRevenue))"/><p class="tiny">图表为数值展示；下表为服务端精确金额。</p><ElTable :data="sales.trend" empty-text="暂无数据" max-height="360"><ElTableColumn prop="date" label="自然日" min-width="110"/><ElTableColumn prop="completedOrders" label="成交订单" min-width="95"/><ElTableColumn prop="gamesSold" label="授权销量" min-width="95"/><ElTableColumn prop="simulatedRevenue" label="模拟成交额（CNY）" min-width="160"/></ElTable></section>
      <section class="panel section"><h2>游戏销量排名</h2><ElTable :data="sales.gameRanking" empty-text="暂无成交"><ElTableColumn prop="gameName" label="游戏" min-width="150"/><ElTableColumn prop="gamesSold" label="授权销量" min-width="90"/><ElTableColumn prop="simulatedRevenue" label="模拟成交额（CNY）" min-width="150"/></ElTable></section>
      <section class="panel section"><h2>当前分类销售</h2><p class="muted">使用当前 CATEGORY 关系；多分类游戏可重复归类，不可将分类合计作为总成交额。</p><ElTable :data="sales.categorySales" empty-text="暂无分类销售"><ElTableColumn prop="categoryName" label="分类" min-width="120"/><ElTableColumn prop="gamesSold" label="归类销量" min-width="90"/><ElTableColumn prop="simulatedRevenue" label="模拟成交额（CNY）" min-width="150"/></ElTable></section>
      <section v-if="browse" class="panel section"><h2>游戏浏览热度</h2><p class="muted">成功公开详情请求次数，含游客及缓存命中，不是独立访客数。</p><SalesChart kind="bar" metric="浏览次数" :labels="browse.ranking.map(x=>x.gameName)" :values="browse.ranking.map(x=>x.viewCount)"/><ElTable :data="browse.ranking" empty-text="暂无浏览记录"><ElTableColumn prop="gameName" label="游戏" min-width="160"/><ElTableColumn prop="viewCount" label="浏览次数" min-width="100"/></ElTable></section>
    </template>
  </template>
</template>
