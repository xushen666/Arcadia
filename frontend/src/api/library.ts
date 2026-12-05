// AI 辅助生成（S4.3）：API-47～51。
import { request } from './request'
import type { PageResult, Result } from '../types/common'
import type { LibraryDetail, LibraryItem, WishlistItem } from '../types/library'
export async function fetchLibrary(query: { keyword?: string; categoryIds?: string[]; page: number; pageSize?: number; sortBy?: string }) {
  const params = new URLSearchParams()
  for (const [key,value] of Object.entries(query)) {
    if (value === undefined || value === '') continue
    if (Array.isArray(value)) value.forEach(v => params.append(key,v))
    else params.append(key,String(value))
  }
  return (await request.get<Result<PageResult<LibraryItem>>>('/me/library',{params})).data.data!
}
export const fetchLibraryDetail = async (id: string) => (await request.get<Result<LibraryDetail>>('/me/library/'+encodeURIComponent(id))).data.data!
export const fetchWishlist = async (page: number,sortBy: string) => (await request.get<Result<PageResult<WishlistItem>>>('/me/wishlist',{params:{page,sortBy}})).data.data!
export const addWishlist = async (id: string) => (await request.put<Result<WishlistItem>>('/me/wishlist/items/'+encodeURIComponent(id))).data.data!
export const removeWishlist = (id: string) => request.delete<Result<null>>('/me/wishlist/items/'+encodeURIComponent(id))
