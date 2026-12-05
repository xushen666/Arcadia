// AI 辅助生成（S4.4）：全局购物车数量使用 API-34 的可购买数量。
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { fetchCart } from '../api/trade'
import { useAuthStore } from './auth'

export const useCartStore = defineStore('cart', () => {
  const auth = useAuthStore()
  const snapshot = ref<{ token: string; count: number } | null>(null)
  const count = computed(() => auth.isPlayer && snapshot.value?.token === auth.token
    ? snapshot.value?.count
    : undefined)
  let sequence = 0

  async function load() {
    const request = ++sequence
    const token = auth.token
    if (!token || !auth.isPlayer) {
      snapshot.value = null
      return null
    }
    try {
      const cart = await fetchCart()
      if (request === sequence && auth.token === token) {
        snapshot.value = { token, count: cart.purchasableCount }
      }
      return cart
    } catch (error) {
      if (request === sequence && auth.token === token) snapshot.value = null
      throw error
    }
  }

  function refresh() {
    // 角标取数失败时隐藏计数，购物车页仍会显示可重试的错误。
    void load().catch(() => undefined)
  }

  return { count, load, refresh }
})
