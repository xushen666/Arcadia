<!-- AI 辅助生成（S3）：复用已选分界之门 SVG；商城功能在 Catalog 阶段建设。 -->
<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
import ThemeToggle from '../components/common/ThemeToggle.vue'
</script>
<template>
  <header class="site-header">
    <div class="site-wrap header-content">
      <RouterLink to="/" class="brand" aria-label="Arcadia 首页">
        <svg viewBox="0 0 64 64" aria-hidden="true">
          <path fill="currentColor" d="M30 5 4 58h13L36 19l-6-14ZM39 18l21 40H47L33 31l6-13ZM24 58V44l8-9 8 9v14h-6V47l-2-3-2 3v11z"/>
        </svg>
        ARCADIA
      </RouterLink>
      <ThemeToggle />
    </div>
  </header>
  <main class="site-wrap main-content"><RouterView /></main>
  <footer class="site-footer"><div class="site-wrap">Arcadia · Discover Worlds Beyond.</div></footer>
</template>
