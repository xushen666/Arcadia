<!-- AI 辅助生成（S3/S4.1）：商城双层导航布局（遵循 S2.2 §3 与 S2.3 规范）。 -->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import BrandLogo from '../components/common/BrandLogo.vue'
import ThemeToggle from '../components/common/ThemeToggle.vue'
import { describeRequestError } from '../api/request'
import { useAuthStore } from '../stores/auth'
import { useCartStore } from '../stores/cart'
import { showNotice } from '../utils/notify'

const auth = useAuthStore()
const cart = useCartStore()
const route = useRoute()
const router = useRouter()

watch(() => [auth.isPlayer, auth.token, route.path] as const, ([isPlayer, , path]) => {
  if (isPlayer && path !== '/cart') cart.refresh()
}, { immediate: true })

const menuOpen = ref(false)
const menuRef = ref<HTMLElement | null>(null)
const menuTriggerRef = ref<HTMLButtonElement | null>(null)
const avatarBroken = ref(false)
const searchKeyword = ref('')

watch(
  () => auth.user?.avatarUrl,
  () => {
    avatarBroken.value = false
  },
)

watch(
  () => [route.path, route.query.keyword] as const,
  ([path, kw]) => {
    menuOpen.value = false
    if (path === '/browse' && typeof kw === 'string') {
      searchKeyword.value = kw
    } else if (path !== '/browse') {
      searchKeyword.value = ''
    }
  },
  { immediate: true },
)

const onLibrarySection = computed(
  () => route.path === '/library' || route.path.startsWith('/library/'),
)

const showStoreSubnav = computed(
  () =>
    route.path === '/' ||
    route.path === '/browse' ||
    route.path.startsWith('/games/') ||
    route.path === '/wishlist',
)

const avatarInitial = computed(() => {
  const name = auth.user?.nickname || auth.user?.username || ''
  return name ? name.charAt(0).toUpperCase() : ''
})

function toggleMenu() {
  menuOpen.value = !menuOpen.value
}

function closeMenuAndRestoreFocus() {
  if (!menuOpen.value) return
  menuOpen.value = false
  menuTriggerRef.value?.focus()
}

function handleDocumentClick(event: MouseEvent) {
  if (!menuOpen.value || !menuRef.value) return
  if (!menuRef.value.contains(event.target as Node)) {
    menuOpen.value = false
  }
}

onMounted(() => {
  document.addEventListener('click', handleDocumentClick)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleDocumentClick)
})

function submitSearch() {
  const trimmed = searchKeyword.value.trim()
  const nextQuery: Record<string, string | string[]> = {}
  if (route.path === '/browse') {
    for (const [k, v] of Object.entries(route.query)) {
      if (k !== 'keyword' && k !== 'page' && v != null) {
        nextQuery[k] = Array.isArray(v) ? v.filter((x): x is string => typeof x === 'string') : String(v)
      }
    }
  }
  if (trimmed) {
    nextQuery.keyword = trimmed
  }
  void router.push({ path: '/browse', query: nextQuery })
}

async function handleLogout() {
  menuOpen.value = false
  try {
    await auth.logout()
    showNotice('已退出登录', 'success')
    void router.push('/')
  } catch (err) {
    showNotice(`退出登录失败：${describeRequestError(err)}`, 'error')
  }
}
</script>

<template>
  <header class="global">
    <div class="wrap">
      <BrandLogo to="/" />
      <nav class="nav" aria-label="全局导航">
        <RouterLink to="/" :class="{ active: !onLibrarySection }">商城</RouterLink>
        <RouterLink
          v-if="!auth.isAdmin"
          to="/library"
          :class="{ active: onLibrarySection }"
        >
          游戏库
        </RouterLink>
      </nav>

      <div class="utility">
        <ThemeToggle />

        <RouterLink
          v-if="!auth.isAdmin"
          to="/cart"
          class="iconbtn"
          :aria-label="cart.count === undefined ? '购物车' : `购物车，${cart.count} 件可购买商品`"
        >
          <svg class="icon" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="9" cy="20" r="1.5" />
            <circle cx="18" cy="20" r="1.5" />
            <path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.8a2 2 0 0 0 2-1.6L21 7H6" />
          </svg>
          <span class="mobile-hide">购物车</span>
          <span v-if="cart.count !== undefined" aria-hidden="true">{{ cart.count }}</span>
        </RouterLink>

        <div ref="menuRef" class="menu-anchor" @keydown.esc="closeMenuAndRestoreFocus">
          <button
            id="account-menu-trigger"
            ref="menuTriggerRef"
            type="button"
            class="iconbtn"
            aria-haspopup="menu"
            :aria-expanded="menuOpen"
            aria-label="账户菜单"
            @click="toggleMenu"
          >
            <span class="avatar">
              <img
                v-if="auth.user?.avatarUrl && !avatarBroken"
                :src="auth.user.avatarUrl"
                alt=""
                @error="avatarBroken = true"
              />
              <span v-else-if="avatarInitial">{{ avatarInitial }}</span>
              <svg v-else class="icon" viewBox="0 0 24 24" aria-hidden="true">
                <circle cx="12" cy="8" r="4" />
                <path d="M4 20c1.8-3.8 5-6 8-6s6.2 2.2 8 6" />
              </svg>
            </span>
            <span class="mobile-hide">{{ auth.user?.nickname || '账户' }}</span>
          </button>

          <div v-if="menuOpen" id="account-menu" class="menu" role="menu">
            <template v-if="!auth.isAuthenticated">
              <RouterLink to="/login" role="menuitem">登录</RouterLink>
              <RouterLink to="/register" role="menuitem">注册</RouterLink>
            </template>
            <template v-else>
              <RouterLink to="/profile" role="menuitem">个人资料</RouterLink>
              <template v-if="auth.isAdmin">
                <RouterLink to="/admin" role="menuitem">管理后台</RouterLink>
              </template>
              <template v-else>
                <RouterLink to="/library" role="menuitem">游戏库</RouterLink>
                <RouterLink to="/wishlist" role="menuitem">愿望单</RouterLink>
                <RouterLink to="/orders" role="menuitem">我的订单</RouterLink>
              </template>
              <button type="button" role="menuitem" @click="handleLogout">退出登录</button>
            </template>
          </div>
        </div>
      </div>
    </div>
  </header>

  <main class="wrap main">
    <div v-if="showStoreSubnav" class="subnav">
      <form class="search" @submit.prevent="submitSearch">
        <svg class="icon" viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="11" cy="11" r="7" />
          <path d="m20 20-3.5-3.5" />
        </svg>
        <input
          v-model="searchKeyword"
          name="keyword"
          aria-label="搜索游戏"
          placeholder="搜索游戏"
          maxlength="100"
        />
      </form>
      <nav class="tabs" aria-label="商城导航">
        <RouterLink to="/" :class="{ active: route.path === '/' }">发现</RouterLink>
        <RouterLink to="/browse" :class="{ active: route.path === '/browse' }">浏览</RouterLink>
        <RouterLink
          v-if="!auth.isAdmin"
          to="/wishlist"
          :class="{ active: route.path === '/wishlist' }"
        >
          愿望单
        </RouterLink>
      </nav>
    </div>
    <div v-else class="subnav-spacer" />

    <RouterView />
  </main>

  <footer class="foot">
    <div class="wrap">
      <BrandLogo to="/" />
      <p>Discover Worlds Beyond. · 探索不止一个世界。</p>
    </div>
  </footer>
</template>
