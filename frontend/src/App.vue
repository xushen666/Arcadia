<!-- AI 辅助生成（S3/S4.1）：根组件，初始化主题并承载路由视图与全局提示条。 -->
<script setup lang="ts">
import { watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import AppNotice from './components/common/AppNotice.vue'
import { useAuthStore } from './stores/auth'
import { useThemeStore } from './stores/theme'
import { showNotice } from './utils/notify'

useThemeStore()
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

watch(
  () => auth.sessionExpiredNotice,
  (expired) => {
    if (!expired) return
    auth.sessionExpiredNotice = false
    showNotice('登录凭证已失效，请重新登录', 'error')
    if (route.meta.access && route.meta.access !== 'PUBLIC') {
      void router.replace({
        path: '/login',
        query: { redirect: route.fullPath },
      })
    }
  },
)
</script>

<template>
  <RouterView />
  <AppNotice />
</template>
