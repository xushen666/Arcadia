<!-- AI 辅助生成（S4.6）：ECharts 仅用于可视化；金额精确值保留在报表表格。 -->
<script setup lang="ts">
import { onMounted,onBeforeUnmount,ref,watch } from 'vue'
import * as echarts from 'echarts'
import { useThemeStore } from '../../stores/theme'
const props=defineProps<{labels:string[];values:number[];kind:'line'|'bar';metric:string}>()
const theme=useThemeStore(),element=ref<HTMLDivElement|null>(null)
let chart:echarts.ECharts|null=null,observer:ResizeObserver|null=null
function draw(){
  if(!chart)return
  const dark=theme.resolved==='dark',text=dark?'#a8adb8':'#626875',line=dark?'#30333b':'#dedfe5'
  const series:echarts.SeriesOption=props.kind==='line'?{type:'line',data:props.values,showSymbol:props.values.length<16,smooth:false,areaStyle:{opacity:0.08}}:{type:'bar',data:props.values,barMaxWidth:38}
  chart.setOption({animation:false,color:[dark?'#9cb7ff':'#285bd4'],backgroundColor:'transparent',grid:{left:12,right:18,top:20,bottom:24,containLabel:true},tooltip:{trigger:'axis',renderMode:'richText'},xAxis:{type:'category',data:props.labels,axisLabel:{color:text,hideOverlap:true,rotate:props.labels.length>10?30:0},axisLine:{lineStyle:{color:line}}},yAxis:{type:'value',name:props.metric,nameTextStyle:{color:text},min:0,axisLabel:{color:text},splitLine:{lineStyle:{color:line}}},series:[series]},true)
}
onMounted(()=>{if(!element.value)return;chart=echarts.init(element.value);observer=new ResizeObserver(()=>chart?.resize());observer.observe(element.value);draw()})
watch(()=>[props.labels,props.values,props.kind,props.metric,theme.resolved],draw,{deep:true})
onBeforeUnmount(()=>{observer?.disconnect();chart?.dispose();chart=null})
</script>
<template><div v-if="!labels.length" class="empty muted">暂无统计数据</div><div ref="element" v-show="labels.length>0" class="chart-box" role="img" :aria-label="metric+'统计图'"></div></template>
