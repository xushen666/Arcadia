// AI 辅助生成（S4.4）：批量个人状态，账户或页面切换时废弃旧响应。
import { ref, watch, onScopeDispose, type Ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { fetchGameStates } from '../api/trade'
import { describeRequestError } from '../api/request'
import type { GameState } from '../types/trade'
export function useGameStates(ids:Ref<string[]>){
  const auth=useAuthStore(), states=ref<Record<string,GameState>>({}), loading=ref(false), error=ref('')
  let sequence=0
  async function refresh(){
    const n=++sequence, token=auth.token, batch=[...new Set(ids.value)];states.value={};error.value='';loading.value=false
    if(!auth.isPlayer||!batch.length)return
    loading.value=true
    try{const values=await fetchGameStates(batch);if(n===sequence&&token===auth.token)states.value=Object.fromEntries(values.map(x=>[x.gameId,x]))}
    catch(e){if(n===sequence&&token===auth.token)error.value=describeRequestError(e)}
    finally{if(n===sequence)loading.value=false}
  }
  watch(()=>[auth.token,auth.isPlayer,ids.value.join(',')],refresh,{immediate:true})
  onScopeDispose(()=>{sequence++})
  return {states,loading,error,refresh}
}
