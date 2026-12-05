<!-- AI 辅助生成（S4.1）：管理后台布局（左侧九大模块导航 + 顶部工具栏，遵循 S2.2 §3 / S2.3）。 -->
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import BrandLogo from '../components/common/BrandLogo.vue'
import ThemeToggle from '../components/common/ThemeToggle.vue'
import { describeRequestError } from '../api/request'
import { useAuthStore } from '../stores/auth'
import { showNotice } from '../utils/notify'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const avatarBroken = ref(false)

watch(
  () => auth.user?.avatarUrl,
  () => {
    avatarBroken.value = false
  },
)

const navItems = [
  { path: '/admin', label: '运营总览', exact: true },
  { path: '/admin/games', label: '商品管理', exact: false },
  { path: '/admin/taxonomy', label: '分类标签', exact: false },
  { path: '/admin/promotions', label: '促销管理', exact: false },
  { path: '/admin/orders', label: '订单管理', exact: false },
  { path: '/admin/users', label: '客户管理', exact: false },
  { path: '/admin/reports', label: '统计报表', exact: false },
  { path: '/admin/activity-logs', label: '行为日志', exact: false },
  { path: '/admin/email-tasks', label: '邮件任务', exact: false },
]

function isActive(item: { path: string; exact: boolean }): boolean {
  if (item.exact) return route.path === item.path
  return route.path === item.path || route.path.startsWith(`${item.path}/`)
}

const currentSectionLabel = computed(() => {
  const matched = navItems.find((item) => isActive(item))
  return matched ? matched.label : '管理后台'
})

const avatarInitial = computed(() => {
  const name = auth.user?.nickname || auth.user?.username || 'A'
  return name.charAt(0).toUpperCase()
})

async function handleLogout() {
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
  <div class="admin-shell">
    <aside class="sidebar">
      <BrandLogo to="/admin" />
      <div class="tiny">管理后台</div>
      <nav aria-label="后台导航">
        <RouterLink
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          :class="{ active: isActive(item) }"
          :aria-current="isActive(item) ? 'page' : undefined"
        >
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>
    </aside>

    <div class="admin-content">
      <header class="admin-head">
        <span class="muted">管理后台 / {{ currentSectionLabel }}</span>
        <div class="inline">
          <ThemeToggle />
          <RouterLink to="/" class="textlink">返回商城 ↗</RouterLink>
          <RouterLink to="/profile" class="avatar" aria-label="个人资料">
            <img
              v-if="auth.user?.avatarUrl && !avatarBroken"
              :src="auth.user.avatarUrl"
              alt=""
              @error="avatarBroken = true"
            />
            <span v-else>{{ avatarInitial }}</span>
          </RouterLink>
          <button type="button" class="textlink" @click="handleLogout">退出</button>
        </div>
      </header>

      <main id="main-content" class="admin-body" tabindex="-1">
        <RouterView />
      </main>
    </div>
  </div>
</template>
