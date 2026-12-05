// AI 辅助生成（S4.2）：S1.3 目录契约，ID/金额保留字符串。
import type { ID, Money, DateString, Time } from './common'
export type GameStatus = 'DRAFT' | 'ON_SALE' | 'OFF_SALE' | 'ARCHIVED'
export type TermType = 'CATEGORY' | 'TAG'
export type MediaType = 'COVER' | 'HERO' | 'SCREENSHOT'
export type PromotionPhase = 'UPCOMING' | 'ACTIVE' | 'ENDED' | 'DISABLED'
export interface Term { id: ID; name: string; type: TermType; sortOrder: number }
export interface AdminTerm extends Term { gameCount: number; createdAt: Time }
export interface Media { id: ID; mediaType: MediaType; url: string | null; sortOrder: number; createdAt: Time }
export interface PromotionView { id: ID; name: string; salePrice: Money; startAt: Time; endAt: Time }
export interface AdminPromotion extends PromotionView { gameId: ID; gameName: string; gameStatus: GameStatus; enabled: boolean; phase: PromotionPhase; createdAt: Time; updatedAt: Time }
export interface GameCard { id: ID; name: string; coverUrl: string | null; originalPrice: Money; currentPrice: Money; discountPercent: number; categories: Term[]; tags: Term[]; releaseDate: DateString | null }
export interface GameText { shortDescription: string | null; description: string | null; developer: string | null; publisher: string | null; platforms: string | null; languages: string | null; minimumRequirements: string | null; recommendedRequirements: string | null }
export interface GameDetail extends GameCard, GameText { heroUrl: string | null; screenshots: Media[]; promotion: PromotionView | null }
export interface GameWrite extends GameText { name: string; originalPrice: Money; releaseDate: DateString | null; featuredSort: number | null }
export interface AdminGameCard extends Omit<GameCard, 'discountPercent' | 'currentPrice'> { currentPrice: Money | null; status: GameStatus; featuredSort: number | null; createdAt: Time; updatedAt: Time }
export interface AdminGameDetail extends AdminGameCard, GameText { media: Media[]; promotion: PromotionView | null }
export interface HomeResult { featured: GameCard[]; popular: GameCard[]; discounted: GameCard[]; newReleases: GameCard[] }
export interface GameQuery { keyword?: string; categoryIds?: ID[]; tagIds?: ID[]; minPrice?: Money; maxPrice?: Money; discountOnly?: boolean; freeOnly?: boolean; page?: number; pageSize?: number; sortBy?: 'RELEASE_DATE' | 'PRICE' | 'SALES' | 'NAME' }
export interface AdminGameQuery { keyword?: string; status?: GameStatus; categoryIds?: ID[]; tagIds?: ID[]; page?: number; pageSize?: number; sortBy?: 'CREATED_AT' | 'UPDATED_AT' | 'NAME' | 'PRICE' }
export interface TermQuery { keyword?: string; type?: TermType; page?: number; pageSize?: number; sortBy?: 'SORT_ORDER' | 'NAME' | 'CREATED_AT' }
export interface TermWrite { name: string; type: TermType; sortOrder: number }
export interface PromotionQuery { gameId?: ID; keyword?: string; enabled?: boolean; phase?: PromotionPhase; page?: number; pageSize?: number; sortBy?: 'START_AT' | 'END_AT' | 'CREATED_AT' }
export interface PromotionWrite { gameId: ID; name: string; salePrice: Money; startAt: Time; endAt: Time; enabled: boolean }
