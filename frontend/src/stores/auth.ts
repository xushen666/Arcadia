// AI 辅助生成（S4.1）：Pinia 单 JWT 认证状态管理（sessionStorage 保存、恢复及账户切换清理，遵循 S1.4 §6.2 / S1.5 A07）。
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { configureAuthBridge, extractApiError } from '../api/request'
import { fetchMyProfile, loginAccount, logoutAccount } from '../api/user'
import type { LoginPayload, LoginResult, UserBrief, UserProfile, UserRole } from '../types/user'

const TOKEN_STORAGE_KEY = 'arcadia-access-token'

type AccountChangeListener = (nextUserId: string | null) => void
const accountChangeListeners = new Set<AccountChangeListener>()

export function onAccountChanged(listener: AccountChangeListener): () => void {
  accountChangeListeners.add(listener)
  return () => accountChangeListeners.delete(listener)
}

function notifyAccountChanged(nextUserId: string | null) {
  for (const listener of accountChangeListeners) {
    listener(nextUserId)
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(sessionStorage.getItem(TOKEN_STORAGE_KEY))
  const user = ref<UserProfile | UserBrief | null>(null)
  const initialized = ref(false)
  const initializingPromise = ref<Promise<void> | null>(null)
  const restoreError = ref<string>('')
  const sessionExpiredNotice = ref<boolean>(false)

  const isAuthenticated = computed(() => Boolean(token.value && user.value))
  const isRestorationPending = computed(() => Boolean(token.value && !user.value && restoreError.value))
  const isRestoring = computed(() => initializingPromise.value !== null)
  const role = computed<UserRole | 'GUEST'>(() => (user.value ? user.value.role : 'GUEST'))
  const isPlayer = computed(() => role.value === 'PLAYER')
  const isAdmin = computed(() => role.value === 'ADMIN')

  function persistToken(nextToken: string | null) {
    token.value = nextToken
    if (nextToken) {
      sessionStorage.setItem(TOKEN_STORAGE_KEY, nextToken)
    } else {
      sessionStorage.removeItem(TOKEN_STORAGE_KEY)
    }
  }

  function clearLocalSession({ preserveRecovery = false } = {}) {
    persistToken(null)
    user.value = null
    restoreError.value = ''
    initialized.value = true
    if (!preserveRecovery) {
      notifyAccountChanged(null)
    }
  }

  configureAuthBridge({
    getToken: () => token.value,
    onTokenInvalidated: (invalidatedToken: string) => {
      if (token.value && token.value === invalidatedToken) {
        // 同账号重新登录后仍可恢复未确认的下单请求，账号变更时再清理。
        clearLocalSession({ preserveRecovery: true })
        sessionExpiredNotice.value = true
      }
    },
  })

  async function ensureInitialized(): Promise<void> {
    if (initializingPromise.value) {
      await initializingPromise.value
      return
    }
    if (initialized.value) return
    if (!token.value) {
      initialized.value = true
      return
    }
    const activeToken = token.value
    const task = (async () => {
      try {
        const profile = await fetchMyProfile()
        if (token.value === activeToken) {
          user.value = profile
          restoreError.value = ''
          notifyAccountChanged(profile.id)
        }
      } catch (err) {
        const info = extractApiError(err)
        if (info.status === 401) {
          if (token.value === activeToken) {
            clearLocalSession({ preserveRecovery: true })
          }
        } else if (token.value === activeToken) {
          // 503 或网络抖动不误注销，保留令牌；显式重试后恢复身份。
          restoreError.value = info.message
        }
      } finally {
        if (token.value === activeToken) initialized.value = true
        initializingPromise.value = null
      }
    })()
    initializingPromise.value = task
    await task
  }

  async function retryRestore(): Promise<void> {
    if (initializingPromise.value) {
      await initializingPromise.value
      return
    }
    if (!token.value || user.value) return
    initialized.value = false
    await ensureInitialized()
  }

  async function login(payload: LoginPayload): Promise<LoginResult> {
    const result = await loginAccount(payload)
    const prevId = user.value?.id ?? null
    persistToken(result.accessToken)
    user.value = result.user
    restoreError.value = ''
    sessionExpiredNotice.value = false
    initialized.value = true
    if (prevId !== result.user.id) {
      notifyAccountChanged(result.user.id)
    }
    return result
  }

  async function refreshProfile(): Promise<UserProfile | null> {
    if (!token.value) return null
    const activeToken = token.value
    const profile = await fetchMyProfile()
    if (token.value === activeToken) {
      user.value = profile
      restoreError.value = ''
    }
    return token.value === activeToken ? profile : null
  }

  function applyUpdatedProfile(profile: UserProfile, expectedToken: string | null) {
    if (expectedToken && token.value === expectedToken && user.value?.id === profile.id) {
      user.value = profile
    }
  }

  function applyUpdatedAvatar(avatarUrl: string | null, expectedToken: string | null) {
    if (expectedToken && token.value === expectedToken && user.value) {
      user.value = { ...user.value, avatarUrl }
    }
  }

  /**
   * 仅当服务端成功记录撤销（或令牌已在服务端失效返回 401）时清除本地会话；
   * 503/网络故障抛出错误，不谎称服务端已撤销（S1.3 §2.5）。
   */
  async function logout(): Promise<void> {
    if (!token.value) {
      clearLocalSession()
      return
    }
    const activeToken = token.value
    try {
      await logoutAccount()
      if (token.value === activeToken) clearLocalSession()
    } catch (err) {
      const info = extractApiError(err)
      if (info.status === 401) {
        // 拦截器可能已清除此令牌；不得清除随后登录的新账户。
        if (token.value === activeToken || token.value === null) clearLocalSession()
        return
      }
      throw err
    }
  }

  return {
    token,
    user,
    initialized,
    restoreError,
    sessionExpiredNotice,
    isAuthenticated,
    isRestorationPending,
    isRestoring,
    retryRestore,
    role,
    isPlayer,
    isAdmin,
    ensureInitialized,
    login,
    refreshProfile,
    applyUpdatedProfile,
    applyUpdatedAvatar,
    logout,
    clearLocalSession,
  }
})
