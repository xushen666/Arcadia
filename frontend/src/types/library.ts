// AI 辅助生成（S4.3）。
import type { ID, Money, DateString, Time } from './common'
import type { GameStatus, GameText, Media, Term } from './catalog'
export interface RelatedGame { id: ID; name: string; coverUrl: string | null; status: GameStatus; originalPrice: Money; currentPrice: Money | null; discountPercent: number }
export interface LibraryItem { game: RelatedGame; acquiredAt: Time }
export interface LibraryDetail extends LibraryItem, GameText { releaseDate: DateString | null; heroUrl: string | null; screenshots: Media[]; categories: Term[]; tags: Term[] }
export interface WishlistItem { game: RelatedGame; createdAt: Time; purchasable: boolean; unavailableReason: 'GAME_UNAVAILABLE' | 'GAME_ALREADY_OWNED' | null }
