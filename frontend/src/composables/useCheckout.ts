// AI 辅助生成（S4.4）：订单未知结果时原键原请求重放，不自动生成新请求。
import { ref, watch, type Ref } from 'vue'
import { useAuthStore,onAccountChanged } from '../stores/auth'
import { fetchQuote,createOrder,describePurchaseError } from '../api/trade'
import { extractApiError,describeRequestError } from '../api/request'
import type { ConfirmedItem,Quote,OrderDetail } from '../types/trade'
const STORAGE='arcadia-checkout-pending'
interface Pending {userId:string;key:string;items:ConfirmedItem[]}
function read():Pending|null{try{const v=JSON.parse(sessionStorage.getItem(STORAGE)||'null') as Pending|null;return v&&typeof v.userId==='string'&&typeof v.key==='string'&&Array.isArray(v.items)?v:null}catch{return null}}
onAccountChanged(next=>{const value=read();if(value&&next!==value.userId)sessionStorage.removeItem(STORAGE)})
export function useCheckout(ids:Ref<string[]>){
 const auth=useAuthStore(),quote=ref<Quote|null>(null),pending=ref<Pending|null>(null),error=ref(''),busy=ref(false),uncertain=ref(false)
 let seq=0
 function current(){return auth.user?.id||null}
 function clear(){sessionStorage.removeItem(STORAGE);pending.value=null;uncertain.value=false}
 async function load(){
   const n=++seq,token=auth.token;busy.value=false;quote.value=null;error.value='';pending.value=null;uncertain.value=false
   const stored=read();if(stored&&stored.userId===current()){pending.value=stored;uncertain.value=true;error.value='上次下单结果尚未确认，请重放原请求。';return}
   if(!auth.isPlayer)return
   if(!ids.value.length||ids.value.length>50){error.value='请选择 1～50 款游戏';return}
   busy.value=true
   try{const q=await fetchQuote(ids.value);if(n===seq&&token===auth.token)quote.value=q}catch(e){if(n===seq&&token===auth.token)error.value=describePurchaseError(e)}finally{if(n===seq)busy.value=false}
 }
 watch(()=>[auth.token,auth.user?.id,ids.value.join(',')],load,{immediate:true})
 async function submit():Promise<OrderDetail|null>{
   if(busy.value||!auth.isPlayer||!current())return null
   const token=auth.token,uid=current()!,n=++seq
   const recoveringUnknownOrder = uncertain.value
   let request=pending.value
   if(!request){if(!quote.value)return null;request={userId:uid,key:crypto.randomUUID(),items:quote.value.items.map(i=>({gameId:i.gameId,confirmedPrice:i.finalPrice}))}}
   if(request.userId!==uid)return null
   pending.value=request
   try{sessionStorage.setItem(STORAGE,JSON.stringify(request))}catch{error.value='无法保存下单恢复信息，请检查浏览器存储。';return null}
   busy.value=true;error.value=''
   try{
      const order=await createOrder(request.key,request.items)
      if(token!==auth.token||uid!==current()||n!==seq)return null
      clear();return order
   }catch(e){
      if(token!==auth.token||uid!==current()||n!==seq)return null
      const info=extractApiError(e)
      if (info.status === 429) {
         if (!recoveringUnknownOrder) clear()
         error.value = describeRequestError(e)
         return null
      }
      if(info.code==='IDEMPOTENCY_CONFLICT'){uncertain.value=true;error.value='原幂等键内容冲突，请通过订单列表核查，勿重复下单。';return null}
      if(info.code==='PRICE_CHANGED'&&info.data){clear();quote.value=info.data as Quote;error.value='价格已变化，请重新确认逐款价格。'}
      else if(['GAME_UNAVAILABLE','GAME_ALREADY_OWNED','INVALID_PARAMETER'].includes(info.code)){
         error.value=describePurchaseError(e,quote.value?.items)
         clear();quote.value=null
      }else{uncertain.value=true;error.value='下单结果暂无法确认。请保留原请求并重试。'+describeRequestError(e)}
      return null
   }finally{if(n===seq)busy.value=false}
 }
 return {quote,pending,error,busy,uncertain,load,submit}
}
