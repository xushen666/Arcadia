<!-- AI 辅助生成（S4.4）：报价确认、幂等恢复；不在下单时声称已支付。 -->
<script setup lang="ts">
import { computed } from 'vue'
import { useRoute,useRouter,RouterLink } from 'vue-router'
import { useCheckout } from '../../composables/useCheckout'
const route=useRoute(),router=useRouter()
const ids=computed(()=>{const v=route.query.gameIds;return (Array.isArray(v)?v:[v]).filter((x):x is string=>typeof x==='string')})
const {quote,pending,error,busy,uncertain,load,submit}=useCheckout(ids)
async function confirm(){const order=await submit();if(order)await router.replace('/orders/'+encodeURIComponent(order.orderNo))}
</script>
<template><RouterLink to="/cart" class="back-link">返回购物车</RouterLink><h1 class="layout-title">确认订单</h1><p v-if="error" class="field-message" role="alert">{{error}}</p><section v-if="uncertain&&pending" class="panel"><h2>恢复上次下单</h2><p class="muted">原请求的 {{pending.items.length}} 款游戏及确认价已保留，不创建新订单。</p><button class="btn" :disabled="busy" @click="confirm">重试原请求</button><RouterLink class="back-link" to="/orders"> 查看已有订单</RouterLink></section><div v-else-if="quote" class="split"><section><div v-for="item in quote.items" :key="item.gameId" class="lineitem"><div class="info"><h3>{{item.gameName}}</h3><p class="muted">原价 ¥{{item.originalPrice}}</p></div><strong>¥{{item.finalPrice}}</strong></div></section><aside class="panel summary"><h2>确认报价</h2><div class="fact"><span>原价合计</span><span>¥{{quote.originalAmount}}</span></div><div class="fact"><span>优惠</span><span>¥{{quote.discountAmount}}</span></div><div class="fact total"><span>应付</span><span>¥{{quote.totalAmount}}</span></div><p class="muted">创建后锁价 30 分钟，下一步为模拟支付。</p><button class="btn full" :disabled="busy" @click="confirm">确认并创建订单</button></aside></div><div v-else class="empty"><p>{{busy?'获取报价中…':'暂无可确认报价'}}</p><button class="btn secondary" :disabled="busy" @click="load">重新报价</button></div></template>
