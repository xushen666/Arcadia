<!-- AI 辅助生成（S4.2）：A03 基本信息、分类标签、媒体三页签；归档后仅允许解除分类关联。 -->
<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { changeGameStatus, createGame, createMedia, deleteMedia, fetchAdminGame, fetchTaxonomy, reorderMedia, replaceGameTerms, replaceMedia, updateGame } from '../../api/catalog'
import { describeRequestError } from '../../api/request'
import { showNotice } from '../../utils/notify'
import type { AdminGameDetail, GameWrite, Media, MediaType, Term } from '../../types/catalog'
import CatalogArt from '../../components/store/CatalogArt.vue'
const route = useRoute(), router = useRouter()
const id = computed(() => typeof route.params.gameId === 'string' ? route.params.gameId : '')
const detail = ref<AdminGameDetail | null>(null), terms = ref<Term[]>([])
const tab = ref<'basic' | 'terms' | 'media'>('basic'), loading = ref(false), busy = ref(false), error = ref(''), termError = ref('')
const archived = computed(() => detail.value?.status === 'ARCHIVED')
const form = reactive({ name: '', originalPrice: '0.00', shortDescription: '', description: '', developer: '', publisher: '', releaseDate: '', platforms: '', languages: '', minimumRequirements: '', recommendedRequirements: '', featuredSort: '' })
const categoryIds = ref<string[]>([]), tagIds = ref<string[]>([])
const mediaType = ref<MediaType>('COVER'), sortOrder = ref(0), newFile = ref<File | null>(null), fileInput = ref<HTMLInputElement | null>(null)
const textFields = [
  { key: 'name', label: '游戏名称', max: 200, required: true }, { key: 'developer', label: '开发商', max: 150 }, { key: 'publisher', label: '发行商', max: 150 }, { key: 'platforms', label: '平台', max: 200 }, { key: 'languages', label: '语言', max: 500 },
] as const
const longFields = [{ key: 'shortDescription', label: '游戏简介（上架必需）', max: 500 }, { key: 'description', label: '详细介绍', max: 20000 }, { key: 'minimumRequirements', label: '最低配置', max: 10000 }, { key: 'recommendedRequirements', label: '推荐配置', max: 10000 }] as const
const statusLabel = { DRAFT: '草稿', ON_SALE: '在售', OFF_SALE: '下架', ARCHIVED: '归档' } as const
const mediaLabels = { COVER: '封面', HERO: '宣传图', SCREENSHOT: '截图' } as const
const screenshots = computed(() => (detail.value?.media || []).filter(m => m.mediaType === 'SCREENSHOT').slice().sort((a,b) => a.sortOrder-b.sortOrder))
const allowedTerms = computed(() => archived.value ? terms.value.filter(t => detail.value?.categories.some(x=>x.id===t.id) || detail.value?.tags.some(x=>x.id===t.id)) : terms.value)
let sequence = 0
function setDetail(value: AdminGameDetail, resetForm = false) {
  detail.value = value
  if (!resetForm) return
  Object.assign(form, { name: value.name, originalPrice: value.originalPrice, shortDescription: value.shortDescription || '', description: value.description || '', developer: value.developer || '', publisher: value.publisher || '', releaseDate: value.releaseDate || '', platforms: value.platforms || '', languages: value.languages || '', minimumRequirements: value.minimumRequirements || '', recommendedRequirements: value.recommendedRequirements || '', featuredSort: value.featuredSort == null ? '' : String(value.featuredSort) })
  categoryIds.value = value.categories.map(t=>t.id); tagIds.value = value.tags.map(t=>t.id)
}
function resetForm(){ Object.assign(form, { name:'', originalPrice:'0.00', shortDescription:'', description:'', developer:'', publisher:'', releaseDate:'', platforms:'', languages:'', minimumRequirements:'', recommendedRequirements:'', featuredSort:'' }); categoryIds.value=[]; tagIds.value=[] }
async function load() {
  const current = ++sequence, gameId = id.value; loading.value = true; error.value = ''; detail.value = null; tab.value = 'basic'; resetForm()
  try { if (gameId) { const result=await fetchAdminGame(gameId); if(current===sequence)setDetail(result,true) } }
  catch(e){if(current===sequence)error.value=describeRequestError(e)}
  finally{if(current===sequence)loading.value=false}
}
async function loadTerms(){try{terms.value=await fetchTaxonomy();termError.value=''}catch(e){termError.value=describeRequestError(e)}}
watch(id,()=>{void load();void loadTerms()},{immediate:true})
function amount(raw: string) {
  if (!/^(0|[1-9][0-9]{0,9})(\.[0-9]{1,2})?$/.test(raw)) throw new Error('原价必须为非负金额，最多两位小数')
  const [whole,fraction='']=raw.split('.'); return whole+'.'+fraction.padEnd(2,'0')
}
function payload(): GameWrite {
  if(!form.name.trim())throw new Error('请输入游戏名称')
  const sort=form.featuredSort.trim() ? Number(form.featuredSort) : null
  if(sort!==null && (!Number.isInteger(sort)||sort<1||sort>2147483647))throw new Error('推荐顺序必须为正整数')
  return { name:form.name.trim(),originalPrice:amount(form.originalPrice.trim()),shortDescription:form.shortDescription||null,description:form.description||null,developer:form.developer||null,publisher:form.publisher||null,releaseDate:form.releaseDate||null,platforms:form.platforms||null,languages:form.languages||null,minimumRequirements:form.minimumRequirements||null,recommendedRequirements:form.recommendedRequirements||null,featuredSort:sort }
}
async function run(action:()=>Promise<void>) {
  if(busy.value)return
  busy.value=true;error.value=''
  try{await action()}catch(e){error.value=describeRequestError(e)}finally{busy.value=false}
}
async function saveBasic(){ await run(async()=>{
  const value=payload(), gameId=id.value
  const result=gameId?await updateGame(gameId,value):await createGame(value)
  if(id.value!==gameId)return
  setDetail(result,true);showNotice(gameId?'商品信息已保存':'草稿已创建','success')
  if(!gameId)await router.replace('/admin/games/'+result.id+'/edit')
}) }
async function saveTerms(){await run(async()=>{
  const gameId=id.value;if(!gameId)return
  const value=await replaceGameTerms(gameId,categoryIds.value,tagIds.value)
  if(id.value===gameId){setDetail(value);categoryIds.value=value.categories.map(t=>t.id);tagIds.value=value.tags.map(t=>t.id);showNotice('分类标签已保存','success')}
})}
async function setStatus(target:'ON_SALE'|'OFF_SALE'){await run(async()=>{
  const gameId=id.value;if(!gameId)return
  const value=await changeGameStatus(gameId,target);if(id.value===gameId){setDetail(value);showNotice('商品状态已更新','success')}
})}
function selectFile(event:Event){newFile.value=(event.target as HTMLInputElement).files?.[0]||null}
async function reloadMedia(gameId:string){const value=await fetchAdminGame(gameId);if(id.value===gameId)setDetail(value)}
async function addMedia(){await run(async()=>{
  const gameId=id.value;if(!gameId||!newFile.value)throw new Error('请选择图片')
  await createMedia(gameId,mediaType.value,mediaType.value==='SCREENSHOT'?sortOrder.value:0,newFile.value)
  await reloadMedia(gameId);newFile.value=null;if(fileInput.value)fileInput.value.value='';showNotice('媒体已上传','success')
})}
async function replaceFile(m:Media,event:Event){
  const input=event.target as HTMLInputElement,file=input.files?.[0];input.value='';if(!file)return
  await run(async()=>{const gameId=id.value;await replaceMedia(gameId,m.id,file);await reloadMedia(gameId);showNotice('媒体已替换','success')})
}
async function removeMedia(m:Media){
  try{await ElMessageBox.confirm('确认移除此媒体引用？','删除媒体',{type:'warning'})}catch{return}
  await run(async()=>{const gameId=id.value;await deleteMedia(gameId,m.id);await reloadMedia(gameId);showNotice('媒体已移除','success')})
}
async function move(m:Media,delta:number){await run(async()=>{
  const gameId=id.value,items=screenshots.value.map(x=>x.id),i=items.indexOf(m.id),j=i+delta
  if(i<0||j<0||j>=items.length)return
  const moved=items.splice(i,1)[0]!;items.splice(j,0,moved)
  await reorderMedia(gameId,items);await reloadMedia(gameId);showNotice('截图排序已保存','success')
})}
</script>
<template>
  <RouterLink class="back-link" to="/admin/games">← 返回商品管理</RouterLink>
  <div class="titlebar"><div><p class="eyebrow">CATALOG</p><h1>{{ id ? (detail?.name || '编辑商品') : '创建游戏' }}</h1></div><div v-if="detail" class="table-actions"><span class="pill">{{ statusLabel[detail.status] }}</span><button v-if="detail.status === 'DRAFT' || detail.status === 'OFF_SALE'" class="btn" :disabled="busy" @click="setStatus('ON_SALE')">上架</button><button v-if="detail.status === 'ON_SALE'" class="btn secondary" :disabled="busy" @click="setStatus('OFF_SALE')">下架</button></div></div>
  <p v-if="error" class="field-message" role="alert">{{ error }}</p>
  <div v-if="loading" class="empty">正在加载…</div>
  <div v-else-if="id && !detail" class="empty"><button class="btn secondary" @click="load">重新加载</button></div>
  <template v-else>
    <div class="admin-tabs"><button :class="{ active: tab==='basic' }" @click="tab='basic'">基本信息</button><button :class="{ active: tab==='terms' }" :disabled="!id" @click="tab='terms'">分类标签</button><button :class="{ active: tab==='media' }" :disabled="!id" @click="tab='media'">媒体</button></div>
    <p v-if="archived" class="muted">归档商品不可恢复，基本信息和媒体只读；分类仅可解除既有关系。</p>
    <form v-if="tab==='basic'" class="panel admin-form-grid" @submit.prevent="saveBasic">
      <label v-for="field in textFields" :key="field.key" class="field">{{ field.label }}<input v-model="form[field.key]" class="input" :maxlength="field.max" :disabled="archived" /></label>
      <label class="field">原价（CNY）<input v-model="form.originalPrice" class="input" inputmode="decimal" :disabled="archived" required /></label>
      <label class="field">发行日期<input v-model="form.releaseDate" type="date" class="input" :disabled="archived" /></label>
      <label class="field">推荐排序（留空取消推荐）<input v-model="form.featuredSort" type="text" inputmode="numeric" class="input" :disabled="archived" /></label>
      <label v-for="field in longFields" :key="field.key" class="field span2">{{ field.label }}<textarea v-model="form[field.key]" class="input" rows="4" :maxlength="field.max" :disabled="archived" /></label>
      <div class="span2"><button v-if="!archived" class="btn" :disabled="busy" type="submit">{{ id ? '保存基本信息' : '创建草稿' }}</button><p v-if="!id" class="muted">先保存草稿，再设置分类、上传封面及上架。</p></div>
    </form>
    <section v-else-if="tab==='terms'" class="panel">
      <p v-if="termError" class="field-message">{{ termError }} <button class="textlink" @click="loadTerms">重试</button></p>
      <div class="filtergroup"><h3>分类</h3><label v-for="term in allowedTerms.filter(t=>t.type==='CATEGORY')" :key="term.id"><input v-model="categoryIds" type="checkbox" :value="term.id" /> {{ term.name }}</label></div>
      <div class="filtergroup"><h3>标签</h3><label v-for="term in allowedTerms.filter(t=>t.type==='TAG')" :key="term.id"><input v-model="tagIds" type="checkbox" :value="term.id" /> {{ term.name }}</label></div>
      <button class="btn" :disabled="busy || !!termError" @click="saveTerms">保存分类与标签</button>
    </section>
    <section v-else class="panel">
      <form v-if="!archived" class="filters-row" @submit.prevent="addMedia">
        <label>媒体类型<select v-model="mediaType" class="input"><option value="COVER">封面</option><option value="HERO">宣传图</option><option value="SCREENSHOT">截图</option></select></label>
        <label v-if="mediaType==='SCREENSHOT'">排序<input v-model.number="sortOrder" type="number" min="0" step="1" class="input" /></label>
        <label>图片（JPEG/PNG/WebP，最大 10 MiB）<input ref="fileInput" type="file" accept="image/jpeg,image/png,image/webp" @change="selectFile" /></label>
        <button class="btn" :disabled="busy || !newFile" type="submit">上传媒体</button>
      </form>
      <div v-if="!detail?.media.length" class="empty">暂无媒体，商品上架前需要上传封面。</div>
      <div v-for="m in detail?.media || []" :key="m.id" class="catalog-media-row">
        <CatalogArt :url="m.url" :alt="mediaLabels[m.mediaType]" /><div><strong>{{ mediaLabels[m.mediaType] }}</strong><p class="tiny">位置 {{ m.sortOrder }}</p></div>
        <div v-if="!archived" class="table-actions">
          <label class="btn ghost catalog-replace">替换<input type="file" accept="image/jpeg,image/png,image/webp" :disabled="busy" @change="replaceFile(m,$event)" /></label>
          <button v-if="m.mediaType==='SCREENSHOT'" class="btn secondary" :disabled="busy || screenshots[0]?.id===m.id" @click="move(m,-1)">上移</button>
          <button v-if="m.mediaType==='SCREENSHOT'" class="btn secondary" :disabled="busy || screenshots[screenshots.length-1]?.id===m.id" @click="move(m,1)">下移</button>
          <button class="btn danger" :disabled="busy || (detail?.status==='ON_SALE' && m.mediaType==='COVER')" @click="removeMedia(m)">删除</button>
        </div>
      </div>
    </section>
  </template>
</template>
