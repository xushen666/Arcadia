<!-- AI 辅助生成（S4.1）：403 权限不足视图（E01，遵循 S2.2 / S2.4）。 -->
<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
</script>

<template>
  <section class="error-view" aria-labelledby="forbidden-heading">
    <h1 id="forbidden-heading" tabindex="-1">403</h1>
    <h2>没有访问权限</h2>
    <p>
      {{
        auth.isAdmin
          ? '管理员账户不执行玩家专属购买、游戏库或收藏操作。'
          : '当前登录身份无权访问该管理或专属页面。'
      }}
    </p>
    <div class="component-row" style="justify-content: center">
      <RouterLink v-if="auth.isAdmin" to="/admin/users" class="btn">前往管理后台</RouterLink>
      <RouterLink to="/" class="btn secondary">返回商城</RouterLink>
    </div>
  </section>
</template>
