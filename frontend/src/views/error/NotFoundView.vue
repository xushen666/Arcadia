<!-- AI 辅助生成（S3/S4.1）：404 页面不存在视图（E02，遵循 S2.2 / S2.4）。 -->
<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <section class="error-view" aria-labelledby="notfound-heading">
    <h1 id="notfound-heading" tabindex="-1">404</h1>
    <h2>页面不存在</h2>
    <p>请求的页面不存在或当前不可访问，请返回商城继续探索。</p>
    <RouterLink to="/" class="btn">返回商城</RouterLink>
  </section>
</template>
