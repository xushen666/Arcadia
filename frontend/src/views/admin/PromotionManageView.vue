<!-- AI 辅助生成（S4.2）：A05 促销列表与编辑；不允许改变所属游戏或改写已结束价格。 -->
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElTable, ElTableColumn, ElPagination, ElDialog, ElButton } from 'element-plus'
import { createPromotion, fetchAdminGames, fetchPromotions, updatePromotion } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import type { AdminGameCard, AdminPromotion, PromotionPhase, PromotionQuery, PromotionWrite } from '../../types/catalog'
import type { PageResult } from '../../types/common'
import { showNotice } from '../../utils/notify'
const keyword=ref(''),gameId=ref(''),enabled=ref(''),phase=ref<PromotionPhase|''>(''),sortBy=ref<NonNullable<PromotionQuery['sortBy']>>('START_AT')
const page=ref(1),pageSize=ref(20),data=ref<PageResult<AdminPromotion>|null>(null),loading=ref(false),error=ref('')
const dialog=ref(false),busy=ref(false),formError=ref(''),editing=ref<AdminPromotion|null>(null),options=ref<AdminGameCard[]>([]),gameKeyword=ref(''),gameError=ref('')
const form=reactive({gameId:'',name:'',salePrice:'0.00',startAt:'',endAt:'',enabled:true})
const phases:Record<PromotionPhase,string>={UPCOMING:'未开始',ACTIVE:'进行中',ENDED:'已结束',DISABLED:'已停用'}
const archived=computed(()=>editing.value?.gameStatus==='ARCHIVED')
const ended=computed(()=>!!editing.value && Date.parse(editing.value.endAt)<=Date.now())
let sequence=0
async function load(reset=false){
  if(reset)page.value=1;const current=++sequence;loading.value=true;error.value=''
  try{const result=await fetchPromotions({keyword:keyword.value.trim()||undefined,gameId:gameId.value.trim()||undefined,enabled:enabled.value===''?undefined:enabled.value==='true',phase:phase.value||undefined,sortBy:sortBy.value,page:page.value,pageSize:pageSize.value});if(current===sequence)data.value=result}
  catch(e){if(current===sequence)error.value=describeRequestError(e)}finally{if(current===sequence)loading.value=false}
}
async function searchGames(){gameError.value='';try{options.value=(await fetchAdminGames({keyword:gameKeyword.value.trim()||undefined,page:1,pageSize:100,sortBy:'NAME'})).items.filter(g=>g.status!=='ARCHIVED')}catch(e){gameError.value=describeRequestError(e)}}
onMounted(()=>{void load()})
function local(iso:string){const date=new Date(iso);const shifted=new Date(date.getTime()-date.getTimezoneOffset()*60000);return shifted.toISOString().slice(0,19)}
function edit(p:AdminPromotion|null){
  editing.value=p;formError.value='';gameKeyword.value='';gameError.value=''
  Object.assign(form,p?{gameId:p.gameId,name:p.name,salePrice:p.salePrice,startAt:local(p.startAt),endAt:local(p.endAt),enabled:p.enabled}:{gameId:'',name:'',salePrice:'0.00',startAt:'',endAt:'',enabled:true})
  dialog.value=true;if(!p)void searchGames()
}
function amount(raw:string){if(!/^(0|[1-9][0-9]{0,9})(\.[0-9]{1,2})?$/.test(raw))throw new Error('促销价必须为非负金额，最多两位小数');const [whole,fraction='']=raw.split('.');return whole+'.'+fraction.padEnd(2,'0')}
function utc(raw:string){const date=new Date(raw);if(!raw||Number.isNaN(date.getTime()))throw new Error('请选择有效时间');return date.toISOString()}
async function save(){
  busy.value=true;formError.value=''
  try{
    const p=editing.value
    if(p){
      const patch:Partial<Omit<PromotionWrite,'gameId'>>={}
      if(!archived.value){if(form.name.trim()!==p.name)patch.name=form.name.trim()
        if(!ended.value){const price=amount(form.salePrice.trim());if(price!==p.salePrice)patch.salePrice=price
          if(form.startAt!==local(p.startAt))patch.startAt=utc(form.startAt)
          if(form.endAt!==local(p.endAt))patch.endAt=utc(form.endAt)
        }}
      if(form.enabled!==p.enabled)patch.enabled=form.enabled
      if(Object.keys(patch).length===0){dialog.value=false;return}
      await updatePromotion(p.id,patch)
    }else{
      if(!form.gameId||!form.name.trim())throw new Error('请选择商品并输入活动名称')
      await createPromotion({gameId:form.gameId,name:form.name.trim(),salePrice:amount(form.salePrice.trim()),startAt:utc(form.startAt),endAt:utc(form.endAt),enabled:form.enabled})
    }
    dialog.value=false;showNotice('促销已保存','success');await load()
  }catch(e){formError.value=describeRequestError(e)}finally{busy.value=false}
}
async function stop(p:AdminPromotion){busy.value=true;error.value='';try{await updatePromotion(p.id,{enabled:false});showNotice('活动已停用','success');await load()}catch(e){error.value=describeRequestError(e)}finally{busy.value=false}}
</script>
<template>
  <div class="titlebar"><div><p class="eyebrow">CATALOG</p><h1>促销管理</h1></div><button class="btn" @click="edit(null)">创建活动</button></div>
  <form class="filters-row" @submit.prevent="load(true)"><label>活动名称<input v-model="keyword" class="input" /></label><label>游戏 ID<input v-model="gameId" class="input" /></label><label>状态<select v-model="phase" class="input"><option value="">全部阶段</option><option v-for="(label,key) in phases" :key="key" :value="key">{{ label }}</option></select></label><label>启用<select v-model="enabled" class="input"><option value="">全部</option><option value="true">启用</option><option value="false">停用</option></select></label><label>排序<select v-model="sortBy" class="input"><option value="START_AT">开始时间</option><option value="END_AT">结束时间</option><option value="CREATED_AT">创建时间</option></select></label><button class="btn secondary" type="submit" :disabled="loading">查询</button></form>
  <p v-if="error" class="field-message" role="alert">{{ error }}</p><p v-if="loading" class="muted">正在加载…</p>
  <div class="table-wrap"><ElTable :data="data?.items||[]" row-key="id" empty-text="暂无促销"><ElTableColumn prop="name" label="活动" min-width="140" /><ElTableColumn prop="gameName" label="游戏" min-width="140" /><ElTableColumn label="促销价" min-width="90"><template #default="{row}">¥{{ row.salePrice }}</template></ElTableColumn><ElTableColumn label="开始 / 结束" min-width="190"><template #default="{row}">{{ new Date(row.startAt).toLocaleString() }}<div class="tiny">{{ new Date(row.endAt).toLocaleString() }}</div></template></ElTableColumn><ElTableColumn label="阶段" min-width="90"><template #default="{row}"><span class="pill">{{ phases[row.phase as PromotionPhase] }}</span></template></ElTableColumn><ElTableColumn label="操作" min-width="150"><template #default="{row}"><ElButton link :disabled="busy" @click="edit(row as AdminPromotion)">编辑</ElButton><ElButton v-if="row.enabled" link type="danger" :disabled="busy" @click="stop(row as AdminPromotion)">停用</ElButton></template></ElTableColumn></ElTable></div>
  <div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total||0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)" /></div>
  <ElDialog v-model="dialog" :title="editing?'编辑促销':'创建促销'" width="min(560px, 94vw)" :close-on-click-modal="!busy">
    <form class="catalog-dialog-form" @submit.prevent="save">
      <template v-if="!editing"><div class="table-actions"><input v-model="gameKeyword" class="input" placeholder="搜索商品" /><button type="button" class="btn secondary" @click="searchGames">搜索</button></div><p v-if="gameError" class="field-message">{{ gameError }}</p><label class="field">游戏<select v-model="form.gameId" class="input" required><option value="">选择商品</option><option v-for="g in options" :key="g.id" :value="g.id">{{ g.name }} · ¥{{ g.originalPrice }}</option></select></label></template>
      <p v-else class="muted">{{ editing.gameName }} · {{ editing.gameStatus }}</p>
      <label class="field">活动名称<input v-model="form.name" class="input" maxlength="100" :disabled="archived" required /></label>
      <label class="field">促销价<input v-model="form.salePrice" class="input" inputmode="decimal" :disabled="archived||ended" required /></label>
      <label class="field">开始时间（本地时间）<input v-model="form.startAt" type="datetime-local" step="1" class="input" :disabled="archived||ended" required /></label><label class="field">结束时间（本地时间）<input v-model="form.endAt" type="datetime-local" step="1" class="input" :disabled="archived||ended" required /></label>
      <label><input v-model="form.enabled" type="checkbox" :disabled="(ended||archived) && !editing?.enabled" /> 启用</label><p v-if="archived||ended" class="muted">已归档或已结束活动不能重新启用；历史价格与区间保留。</p><p v-if="formError" class="field-message" role="alert">{{ formError }}</p><button class="btn full" :disabled="busy" type="submit">保存</button>
    </form>
  </ElDialog>
</template>
