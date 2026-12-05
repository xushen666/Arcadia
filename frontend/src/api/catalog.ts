// AI 辅助生成（S4.2）：API-12～33；数组查询使用重复参数，不使用逗号或 []。
import { request } from './request'
import type { ID, PageResult, Result } from '../types/common'
import type { AdminGameCard, AdminGameDetail, AdminGameQuery, AdminPromotion, AdminTerm, GameCard, GameDetail, GameQuery, GameStatus, GameWrite, HomeResult, Media, MediaType, PromotionQuery, PromotionWrite, Term, TermQuery, TermType, TermWrite } from '../types/catalog'
const gamePath = (id: ID) => '/admin/games/' + encodeURIComponent(id)
const termPath = (id: ID) => '/admin/taxonomy/' + encodeURIComponent(id)
const promotionPath = (id: ID) => '/admin/promotions/' + encodeURIComponent(id)
async function get<T>(url: string, query?: object): Promise<T> {
  const params = new URLSearchParams()
  if (query) for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === '') continue
    if (Array.isArray(value)) for (const item of value) params.append(key, String(item))
    else params.append(key, String(value))
  }
  const { data } = await request.get<Result<T>>(url, { params })
  if (data.code !== 'SUCCESS' || data.data == null) throw new Error('服务响应格式异常')
  return data.data
}
async function write<T>(method: 'post' | 'patch' | 'put', url: string, payload: unknown): Promise<T> {
  const { data } = await request[method]<Result<T>>(url, payload)
  if (data.code !== 'SUCCESS' || data.data == null) throw new Error('服务响应格式异常')
  return data.data
}
export const fetchHome = () => get<HomeResult>('/store/home')
export const fetchGames = (query: GameQuery) => get<PageResult<GameCard>>('/games', query)
export const fetchGame = (id: ID) => get<GameDetail>('/games/' + encodeURIComponent(id))
export const fetchTaxonomy = (type?: TermType) => get<Term[]>('/taxonomy', { type })
export const fetchAdminGames = (query: AdminGameQuery) => get<PageResult<AdminGameCard>>('/admin/games', query)
export const createGame = (payload: Partial<GameWrite> & Pick<GameWrite, 'name' | 'originalPrice'>) => write<AdminGameDetail>('post', '/admin/games', payload)
export const fetchAdminGame = (id: ID) => get<AdminGameDetail>(gamePath(id))
export const updateGame = (id: ID, payload: Partial<GameWrite>) => write<AdminGameDetail>('patch', gamePath(id), payload)
export const changeGameStatus = (id: ID, status: Extract<GameStatus, 'ON_SALE' | 'OFF_SALE'>) => write<AdminGameDetail>('patch', gamePath(id) + '/status', { status })
export const replaceGameTerms = (id: ID, categoryIds: ID[], tagIds: ID[]) => write<AdminGameDetail>('put', gamePath(id) + '/terms', { categoryIds, tagIds })
export const archiveGame = (id: ID) => request.delete<Result<null>>(gamePath(id))
export const fetchAdminTerms = (query: TermQuery) => get<PageResult<AdminTerm>>('/admin/taxonomy', query)
export const createTerm = (payload: TermWrite) => write<AdminTerm>('post', '/admin/taxonomy', payload)
export const updateTerm = (id: ID, payload: Partial<Omit<TermWrite, 'type'>>) => write<AdminTerm>('patch', termPath(id), payload)
export const deleteTerm = (id: ID) => request.delete<Result<null>>(termPath(id))
export const fetchPromotions = (query: PromotionQuery) => get<PageResult<AdminPromotion>>('/admin/promotions', query)
export const createPromotion = (payload: PromotionWrite) => write<AdminPromotion>('post', '/admin/promotions', payload)
export const updatePromotion = (id: ID, payload: Partial<Omit<PromotionWrite, 'gameId'>>) => write<AdminPromotion>('patch', promotionPath(id), payload)
export function createMedia(gameId: ID, mediaType: MediaType, sortOrder: number, file: File) {
  const data = new FormData(); data.append('file', file); data.append('mediaType', mediaType); data.append('sortOrder', String(sortOrder))
  return write<Media>('post', gamePath(gameId) + '/media', data)
}
export function replaceMedia(gameId: ID, mediaId: ID, file: File) {
  const data = new FormData(); data.append('file', file)
  return write<Media>('put', gamePath(gameId) + '/media/' + encodeURIComponent(mediaId), data)
}
export const reorderMedia = (id: ID, mediaIds: ID[]) => write<Media[]>('put', gamePath(id) + '/media/order', { mediaIds })
export const deleteMedia = (id: ID, mediaId: ID) => request.delete<Result<null>>(gamePath(id) + '/media/' + encodeURIComponent(mediaId))
