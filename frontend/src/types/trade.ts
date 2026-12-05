// AI 辅助生成（S4.4）：金额和 ID 保持字符串。
import type { RelatedGame } from './library'
export type OrderStatus='PENDING'|'COMPLETED'|'CANCELLED'
export type PaymentMethod='MOCK_PAYMENT'|'FREE_CLAIM'
export interface CartItem {game:RelatedGame;createdAt:string;purchasable:boolean;unavailableReason:string|null}
export interface CartResult {items:CartItem[];purchasableCount:number;totalAmount:string}
export interface QuoteItem {gameId:string;gameName:string;originalPrice:string;finalPrice:string}
export interface Quote {items:QuoteItem[];originalAmount:string;discountAmount:string;totalAmount:string}
export interface PurchaseConflict {
  gameId: string
  reason: 'GAME_UNAVAILABLE' | 'GAME_ALREADY_OWNED'
}
export interface PurchaseConflicts { items: PurchaseConflict[] }
export interface ConfirmedItem {gameId:string;confirmedPrice:string}
export interface OrderSummary {orderNo:string;status:OrderStatus;totalAmount:string;itemCount:number;createdAt:string;expiresAt:string;completedAt:string|null;cancelledAt:string|null;payable:boolean}
export interface OrderLine extends QuoteItem {discountAmount:string}
export interface PaymentView {paymentNo:string;paymentMethod:PaymentMethod;amount:string;paidAt:string}
export interface OrderDetail extends OrderSummary {items:OrderLine[];originalAmount:string;discountAmount:string;payment:PaymentView|null}
export interface CustomerBrief {id:string;username:string;nickname:string}
export interface AdminOrderSummary extends OrderSummary {customer:CustomerBrief}
export interface AdminOrderDetail extends OrderDetail {customer:CustomerBrief;emailTask:{id:string;status:string;sentAt:string|null}|null}
export interface PaymentResult {orderNo:string;paymentNo:string;paymentMethod:PaymentMethod;amount:string;status:'COMPLETED';completedAt:string;grantedGameIds:string[]}
export interface GameState {gameId:string;owned:boolean;inCart:boolean;wishlisted:boolean}
export interface OrderQuery {status?:OrderStatus;orderNo?:string;startAt?:string;endAt?:string;page:number;pageSize?:number;sortBy?:string;userId?:string}
