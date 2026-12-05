<!-- AI 辅助生成（S4.2）：A04 分类标签列表、筛选、增改及受引用限制删除。 -->
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElTable, ElTableColumn, ElPagination, ElDialog, ElButton, ElMessageBox } from 'element-plus'
import { createTerm, deleteTerm, fetchAdminTerms, updateTerm } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import type { AdminTerm, TermType, TermQuery } from '../../types/catalog'
import type { PageResult } from '../../types/common'
import { showNotice } from '../../utils/notify'
const type=ref<TermType|''>(''),keyword=ref(''),sortBy=ref<NonNullable<TermQuery['sortBy']>>('SORT_ORDER'),page=ref(1),pageSize=ref(20)
const data=ref<PageResult<AdminTerm>|null>(null),loading=ref(false),error=ref(''),dialog=ref(false),busy=ref(false),formError=ref('')
const editing=ref<AdminTerm|null>(null),form=reactive({name:'',type:'CATEGORY' as TermType,sortOrder:0})
let sequence=0
async function load(reset=false){
  if(reset)page.value=1;const current=++sequence;loading.value=true;error.value=''
  try{const result=await fetchAdminTerms({type:type.value||undefined,keyword:keyword.value.trim()||undefined,sortBy:sortBy.value,page:page.value,pageSize:pageSize.value});if(current===sequence)data.value=result}
  catch(e){if(current===sequence)error.value=describeRequestError(e)}finally{if(current===sequence)loading.value=false}
}
onMounted(()=>{void load()})
function edit(term:AdminTerm|null){editing.value=term;Object.assign(form,term?{name:term.name,type:term.type,sortOrder:term.sortOrder}:{name:'',type:'CATEGORY',sortOrder:0});formError.value='';dialog.value=true}
async function save(){
  busy.value=true;formError.value=''
  try{
    if(!form.name.trim()||!Number.isInteger(form.sortOrder)||form.sortOrder<0||form.sortOrder>2147483647)throw new Error('请输入名称和合法排序')
    if(editing.value)await updateTerm(editing.value.id,{name:form.name.trim(),sortOrder:form.sortOrder})
    else await createTerm({name:form.name.trim(),type:form.type,sortOrder:form.sortOrder})
    dialog.value=false;showNotice('分类项已保存','success');await load()
  }catch(e){formError.value=describeRequestError(e)}finally{busy.value=false}
}
async function remove(term:AdminTerm){
  try{await ElMessageBox.confirm('仅无游戏引用的分类项可以删除。','删除 '+term.name,{type:'warning'})}catch{return}
  busy.value=true;error.value=''
  try{await deleteTerm(term.id);showNotice('分类项已删除','success');await load()}catch(e){error.value=describeRequestError(e)}finally{busy.value=false}
}
</script>
<template>
  <div class="titlebar"><div><p class="eyebrow">CATALOG</p><h1>分类与标签</h1></div><button class="btn" @click="edit(null)">新增分类项</button></div>
  <form class="filters-row" @submit.prevent="load(true)"><label>名称<input v-model="keyword" class="input" /></label><label>类型<select v-model="type" class="input"><option value="">全部</option><option value="CATEGORY">分类</option><option value="TAG">标签</option></select></label><label>排序<select v-model="sortBy" class="input"><option value="SORT_ORDER">展示顺序</option><option value="NAME">名称</option><option value="CREATED_AT">创建时间</option></select></label><button class="btn secondary" type="submit" :disabled="loading">查询</button></form>
  <p v-if="error" class="field-message" role="alert">{{ error }}</p><p v-if="loading" class="muted">正在加载…</p>
  <div class="table-wrap"><ElTable :data="data?.items||[]" empty-text="暂无分类项" row-key="id"><ElTableColumn prop="name" label="名称" min-width="150" /><ElTableColumn label="类型" min-width="90"><template #default="{row}">{{ row.type==='CATEGORY'?'分类':'标签' }}</template></ElTableColumn><ElTableColumn prop="sortOrder" label="展示顺序" min-width="90" /><ElTableColumn prop="gameCount" label="关联游戏数" min-width="110" /><ElTableColumn label="操作" min-width="140"><template #default="{row}"><ElButton link @click="edit(row as AdminTerm)">编辑</ElButton><ElButton link type="danger" :disabled="busy || row.gameCount>0" @click="remove(row as AdminTerm)">删除</ElButton></template></ElTableColumn></ElTable></div>
  <div class="pager"><ElPagination v-model:current-page="page" v-model:page-size="pageSize" :total="data?.total||0" :page-sizes="[10,20,50,100]" layout="prev, pager, next, total, sizes" @current-change="load()" @size-change="load(true)" /></div>
  <ElDialog v-model="dialog" :title="editing?'编辑分类项':'新增分类项'" width="min(480px, 94vw)" :close-on-click-modal="!busy">
    <form class="catalog-dialog-form" @submit.prevent="save"><label class="field">名称<input v-model="form.name" maxlength="50" class="input" required /></label><label class="field">类型<select v-model="form.type" :disabled="!!editing" class="input"><option value="CATEGORY">分类</option><option value="TAG">标签</option></select></label><label class="field">展示顺序<input v-model.number="form.sortOrder" type="number" min="0" max="2147483647" step="1" class="input" required /></label><p v-if="formError" class="field-message">{{ formError }}</p><button class="btn full" :disabled="busy" type="submit">保存</button></form>
  </ElDialog>
</template>
