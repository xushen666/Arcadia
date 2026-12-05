<!-- AI 辅助生成（S4.1）：登录页面（P12 / API-02），支持用户名或邮箱登录及安全重定向。 -->
<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import BrandLogo from '../../components/common/BrandLogo.vue'
import ThemeToggle from '../../components/common/ThemeToggle.vue'
import { describeRequestError, extractApiError } from '../../api/request'
import { resolveSafeRedirect } from '../../router/guard'
import { useAuthStore } from '../../stores/auth'
import type { IdentifierType } from '../../types/user'
import { utf8ByteLength } from '../../utils/format'
import { showNotice } from '../../utils/notify'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const identifierType = ref<IdentifierType>('USERNAME')
const identifier = ref('')
const password = ref('')
const submitting = ref(false)
const errorMessage = ref('')

async function handleRestore() {
  errorMessage.value = ''
  await auth.retryRestore()
  if (auth.isAuthenticated && auth.user) {
    const rawRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(resolveSafeRedirect(rawRedirect, auth.user.role))
  }
}

async function handleSubmit() {
  errorMessage.value = ''
  const trimmedId = identifier.value.trim()
  if (!trimmedId) {
    errorMessage.value = '请输入登录账号。'
    return
  }
  if (!password.value) {
    errorMessage.value = '请输入密码。'
    return
  }
  if (utf8ByteLength(password.value) > 72) {
    errorMessage.value = '密码长度不能超过 72 UTF-8 字节。'
    return
  }

  submitting.value = true
  try {
    const result = await auth.login({
      identifier: trimmedId,
      identifierType: identifierType.value,
      password: password.value,
    })
    const rawRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const target = resolveSafeRedirect(rawRedirect, result.user.role)
    showNotice(`欢迎回来，${result.user.nickname}`, 'success')
    await router.replace(target)
  } catch (err) {
    const info = extractApiError(err)
    if (info.code === 'INVALID_CREDENTIALS') {
      errorMessage.value = '账号或密码不正确。'
    } else {
      errorMessage.value = describeRequestError(err)
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="wrap" style="display: flex; justify-content: space-between; align-items: center; padding-top: 12px">
      <RouterLink to="/" class="textlink">← 返回商城</RouterLink>
      <ThemeToggle />
    </div>

    <section class="auth" aria-labelledby="login-heading">
      <BrandLogo to="/" />
      <h1 id="login-heading" tabindex="-1">欢迎回来</h1>
      <p>登录以访问你的游戏库与个人服务。</p>

      <div v-if="auth.isRestorationPending" role="status" class="field">
        <p>当前登录状态暂时无法确认，已保留原凭证。{{ auth.restoreError }}</p>
        <button type="button" class="btn full" :disabled="auth.isRestoring" @click="handleRestore">
          {{ auth.isRestoring ? '正在恢复…' : '重试恢复登录' }}
        </button>
        <p>也可以使用下方表单重新登录。</p>
      </div>

      <form @submit.prevent="handleSubmit">
        <div class="field">
          <label for="login-method">登录方式</label>
          <select id="login-method" v-model="identifierType" class="input" name="identifierType">
            <option value="USERNAME">用户名</option>
            <option value="EMAIL">邮箱</option>
          </select>
        </div>

        <div class="field">
          <label for="login-identifier">{{ identifierType === 'EMAIL' ? '邮箱' : '用户名' }}</label>
          <input
            id="login-identifier"
            v-model="identifier"
            class="input"
            name="identifier"
            :type="identifierType === 'EMAIL' ? 'email' : 'text'"
            maxlength="254"
            autocomplete="username"
            required
          />
        </div>

        <div class="field">
          <label for="login-password">密码</label>
          <input
            id="login-password"
            v-model="password"
            class="input"
            name="password"
            type="password"
            autocomplete="current-password"
            required
          />
        </div>

        <p v-if="errorMessage" class="field-message" role="alert">{{ errorMessage }}</p>

        <button id="login-submit" type="submit" class="btn full" :disabled="submitting">
          {{ submitting ? '正在登录…' : '登录' }}
        </button>
      </form>

      <p class="gap-top">
        还没有账号？
        <RouterLink to="/register" class="textlink" style="color: var(--link)">注册玩家账号</RouterLink>
      </p>
    </section>
  </div>
</template>
