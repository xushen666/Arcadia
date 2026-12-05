<!-- AI 辅助生成（S4.1）：分阶段建设提示视图，遵循第六章“尚未开发的功能明确保持不可用状态，不使用虚假数据”。 -->
<script setup lang="ts">
import { RouterLink, useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <section class="empty" aria-labelledby="pending-stage-heading">
    <h1 id="pending-stage-heading" tabindex="-1">{{ (route.meta.title as string) || '功能建设中' }}</h1>
    <p>
      当前模块接口与页面将在 {{ (route.meta.stage as string) || '后续阶段' }} 接入真实业务服务，当前不展示模拟数据。
    </p>
    <div class="component-row" style="justify-content: center">
      <RouterLink v-if="route.path.startsWith('/admin')" to="/admin/users" class="btn">
        前往客户管理
      </RouterLink>
      <RouterLink to="/" class="btn secondary">返回商城首页</RouterLink>
    </div>
  </section>
</template>
