// AI 辅助生成（S4.1）：前端路由权限守卫与安全重定向校验（仅改善交互体验，真实权限由后端强制校验）。
import type { Router } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import type { UserRole } from '../types/user'

export type RouteAccess = 'PUBLIC' | 'AUTH' | 'PLAYER' | 'ADMIN'

const PLAYER_ONLY_PREFIX = /^\/(cart|checkout|orders|library|wishlist)(\/|$)/
const ADMIN_ONLY_PREFIX = /^\/admin(\/|$)/
const DISALLOWED_REDIRECT_PATHS = new Set(['/login', '/register', '/403'])

export function resolveSafeRedirect(rawRedirect: string | undefined, role: UserRole): string {
  const defaultTarget = role === 'ADMIN' ? '/admin/users' : '/'
  if (!rawRedirect || typeof rawRedirect !== 'string') {
    return defaultTarget
  }
  const trimmed = rawRedirect.trim()
  if (!trimmed.startsWith('/') || trimmed.startsWith('//') || trimmed.includes('\\')) {
    return defaultTarget
  }
  const pathname = trimmed.split('?')[0].split('#')[0]
  if (DISALLOWED_REDIRECT_PATHS.has(pathname)) {
    return defaultTarget
  }
  if (ADMIN_ONLY_PREFIX.test(pathname) && role !== 'ADMIN') {
    return '/'
  }
  if (PLAYER_ONLY_PREFIX.test(pathname) && role !== 'PLAYER') {
    return '/admin/users'
  }
  return trimmed
}

export function installRouterGuards(router: Router) {
  router.beforeEach(async (to) => {
    const auth = useAuthStore()
    await auth.ensureInitialized()

    if (to.meta.title) {
      document.title = `${String(to.meta.title)} · Arcadia`
    } else {
      document.title = 'Arcadia — Discover Worlds Beyond.'
    }

    const access = (to.meta.access as RouteAccess | undefined) || 'PUBLIC'
    if (access === 'PUBLIC') {
      return true
    }

    // 503/网络故障时保留凭证，进入带恢复按钮的登录页，而非将用户当作已退出。
    if (auth.isRestorationPending || !auth.isAuthenticated) {
      return {
        path: '/login',
        query: { redirect: to.fullPath },
      }
    }

    if (access === 'PLAYER' && auth.role !== 'PLAYER') {
      return { path: '/403' }
    }

    if (access === 'ADMIN' && auth.role !== 'ADMIN') {
      return { path: '/403' }
    }

    return true
  })
}
