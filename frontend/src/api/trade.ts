// AI 辅助生成（S4.4）：API-34～46。
import { request } from './request'
import type { Result, PageResult } from '../types/common'
import type { CartItem,CartResult,Quote,ConfirmedItem,OrderDetail,OrderSummary,AdminOrderDetail,AdminOrderSummary,PaymentResult,GameState,OrderQuery } from '../types/trade'
function data<T>(body:Result<T>):T{if(body.code!=='SUCCESS'||body.data==null)throw new Error('无法确认服务响应');return body.data}
const no=(v:string)=>encodeURIComponent(v)
export const fetchCart=async()=>data((await request.get<Result<CartResult>>('/me/cart')).data)
export const addCart=async(id:string)=>data((await request.put<Result<CartItem>>('/me/cart/items/'+no(id))).data)
export const removeCart=(id:string)=>request.delete<Result<null>>('/me/cart/items/'+no(id))
export const clearCart=()=>request.delete<Result<null>>('/me/cart/items')
export const fetchQuote=async(gameIds:string[])=>data((await request.post<Result<Quote>>('/me/checkout/quote',{gameIds})).data)
export const createOrder=async(key:string,items:ConfirmedItem[])=>data((await request.post<Result<OrderDetail>>('/me/orders',{items},{headers:{'Idempotency-Key':key}})).data)
export const fetchOrders=async(params:OrderQuery)=>data((await request.get<Result<PageResult<OrderSummary>>>('/me/orders',{params})).data)
export const fetchOrder=async(orderNo:string)=>data((await request.get<Result<OrderDetail>>('/me/orders/'+no(orderNo))).data)
export const payOrder=async(orderNo:string)=>data((await request.post<Result<PaymentResult>>('/me/orders/'+no(orderNo)+'/pay')).data)
export const cancelOrder=async(orderNo:string)=>data((await request.post<Result<OrderDetail>>('/me/orders/'+no(orderNo)+'/cancel')).data)
export const fetchAdminOrders=async(params:OrderQuery)=>data((await request.get<Result<PageResult<AdminOrderSummary>>>('/admin/orders',{params})).data)
export const fetchAdminOrder=async(orderNo:string)=>data((await request.get<Result<AdminOrderDetail>>('/admin/orders/'+no(orderNo))).data)
export async function fetchGameStates(gameIds:string[]){if(!gameIds.length)return [];const params=new URLSearchParams();gameIds.forEach(id=>params.append('gameIds',id));return data((await request.get<Result<GameState[]>>('/me/game-states',{params})).data)}
