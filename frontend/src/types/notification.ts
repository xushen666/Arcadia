// AI 辅助生成（S4.5）。
export type EmailStatus='PENDING'|'SENDING'|'SENT'|'FAILED'
export interface EmailTask {id:string;status:EmailStatus;sentAt:string|null;orderNo:string;emailType:'PURCHASE_CONFIRMATION';recipient:string;retryCount:number;nextRetryAt:string|null;lastError:string|null;createdAt:string;updatedAt:string}
export interface EmailContent {orderNo:string;gameNames:string[];totalAmount:string;purchasedAt:string}
export interface EmailTaskDetail extends EmailTask {content:EmailContent}
export interface EmailTaskQuery {orderNo?:string;status?:EmailStatus;startAt?:string;endAt?:string;page:number;pageSize?:number;sortBy?:string}
