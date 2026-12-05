<!-- AI 辅助生成（S3）：开发模式显示真实连接探针，不使用虚假成功数据。 -->
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElAlert, ElButton, ElTag } from 'element-plus'
import { describeRequestError, request } from '../../api/request'
import type { Result } from '../../types/common'

interface Health { mysql: 'UP'; redis: 'UP' }
const dev = import.meta.env.DEV
const loading = ref(false)
const health = ref<Health | null>(null)
const error = ref('')
const requestId = ref('')

async function check() {
  loading.value = true
  health.value = null
  error.value = ''
  requestId.value = ''
  try {
    const { data } = await request.get<Result<Health>>('/_dev/health')
    if (data.code !== 'SUCCESS' || !data.data) throw new Error('Unexpected response')
    health.value = data.data
    requestId.value = data.requestId
  } catch (cause) {
    error.value = describeRequestError(cause)
  } finally {
    loading.value = false
  }
}
onMounted(() => { if (dev) void check() })
</script>
<template>
  <section class="intro">
    <p class="eyebrow">ARCADIA</p>
    <h1>Discover Worlds Beyond.</h1>
    <p>探索不止一个世界。</p>
  </section>
  <section v-if="dev" class="health-panel" aria-labelledby="health-title">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h2 id="health-title">S3 · 开发环境连通检查</h2>
        <p class="muted">通过 Vite Proxy 请求真实 Spring Boot、MySQL 与 Redis。</p>
      </div>
      <ElButton type="primary" :loading="loading" @click="check">重新检查</ElButton>
    </div>
    <ElAlert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <div class="status-grid">
      <div v-for="service in ['Spring Boot', 'MySQL', 'Redis']" :key="service" class="service">
        <span>{{ service }}</span>
        <ElTag v-if="health" type="success">UP</ElTag>
        <ElTag v-else type="info">{{ loading ? '检查中' : '未确认' }}</ElTag>
      </div>
    </div>
    <p v-if="requestId" class="muted request-id">requestId: {{ requestId }}</p>
    <p class="muted">此区域只在 Vite 开发模式显示；不代表业务接口已实现。</p>
  </section>
  <p v-else class="muted">Arcadia 工程已初始化，商城功能将在后续阶段开放。</p>
</template>
