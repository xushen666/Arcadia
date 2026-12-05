// AI 辅助生成（S4.4）：API-34～46。
import { describeRequestError, extractApiError, request } from './request'
import type { Result, PageResult } from '../types/common'
import type { CartItem,CartResult,Quote,ConfirmedItem,OrderDetail,OrderSummary,AdminOrderDetail,AdminOrderSummary,PaymentResult,GameState,OrderQuery } from '../types/trade'
import type { PurchaseConflicts, QuoteItem } from '../types/trade'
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

export function describePurchaseError(error: unknown, items: ReadonlyArray<Pick<QuoteItem, 'gameName' | 'gameId'>> = []) {
  const info = extractApiError(error)
  const message = describeRequestError(error)
  if (info.code !== 'GAME_UNAVAILABLE' && info.code !== 'GAME_ALREADY_OWNED') return message

  const conflicts = (info.data as PurchaseConflicts | null)?.items
  if (!Array.isArray(conflicts) || conflicts.length === 0) return message

  const names = new Map(items.map((item) => [item.gameId, item.gameName]))
  const details = conflicts.map(({ gameId, reason }) => {
    const name = names.get(gameId) ?? `游戏 ID ${gameId}`
    return `${name}（${reason === 'GAME_ALREADY_OWNED' ? '已拥有' : '不可购买'}）`
  })
  return `${message}。${details.join('；')}`
}
