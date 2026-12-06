<!-- AI 辅助生成（S4.6）：ECharts 仅用于可视化；金额精确值保留在报表表格。 -->
<script setup lang="ts">
import { ref, watch } from 'vue'
import { init, use, type ECharts } from 'echarts/core'
import { BarChart, LineChart, type BarSeriesOption, type LineSeriesOption } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { useThemeStore } from '../../stores/theme'

// AI 辅助修订（S5.5）：仅引入报表使用的图种、坐标系和渲染器。
use([BarChart, LineChart, GridComponent, TooltipComponent, CanvasRenderer])

const props=defineProps<{labels:string[];values:number[];kind:'line'|'bar';metric:string}>()
const theme=useThemeStore(),element=ref<HTMLDivElement|null>(null)
let chart: ECharts | null = null
function draw(){
  if(!chart)return
  const dark=theme.resolved==='dark',text=dark?'#a8adb8':'#626875',line=dark?'#30333b':'#dedfe5'
  const series:LineSeriesOption|BarSeriesOption=props.kind==='line'?{type:'line',data:props.values,showSymbol:props.values.length<16,smooth:false,areaStyle:{opacity:0.08}}:{type:'bar',data:props.values,barMaxWidth:38}
  chart.setOption({animation:false,color:[dark?'#9cb7ff':'#285bd4'],backgroundColor:'transparent',grid:{left:12,right:18,top:20,bottom:24,containLabel:true},tooltip:{trigger:'axis',renderMode:'richText'},xAxis:{type:'category',data:props.labels,axisLabel:{color:text,hideOverlap:true,rotate:props.labels.length>10?30:0},axisLine:{lineStyle:{color:line}}},yAxis:{type:'value',name:props.metric,nameTextStyle:{color:text},min:0,axisLabel:{color:text},splitLine:{lineStyle:{color:line}}},series:[series]},true)
}
watch(element, (container, _, onCleanup) => {
  if (!container) return

  function updateSize() {
    if (!container?.clientWidth || !container.clientHeight) return
    if (chart) {
      chart.resize()
      return
    }
    chart = init(container)
    draw()
  }

  const observer = new ResizeObserver(updateSize)
  observer.observe(container)
  updateSize()
  onCleanup(() => {
    observer.disconnect()
    chart?.dispose()
    chart = null
  })
}, { flush: 'post' })
watch(()=>[props.labels,props.values,props.kind,props.metric,theme.resolved],draw,{deep:true,flush:'post'})
</script>
<template><div v-if="!labels.length" class="empty muted">暂无统计数据</div><div v-else ref="element" class="chart-box" role="img" :aria-label="metric+'统计图'"></div></template>
