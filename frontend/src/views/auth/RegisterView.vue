<!-- AI 辅助生成（S4.1）：玩家注册页面（P13 / API-01），注册成功后进入登录页（S2.2 R06）。 -->
<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import BrandLogo from '../../components/common/BrandLogo.vue'
import ThemeToggle from '../../components/common/ThemeToggle.vue'
import { describeRequestError } from '../../api/request'
import { registerPlayer } from '../../api/user'
import { useAuthStore } from '../../stores/auth'
import { utf8ByteLength } from '../../utils/format'
import { showNotice } from '../../utils/notify'

const auth = useAuthStore()
const router = useRouter()

const username = ref('')
const email = ref('')
const nickname = ref('')
const password = ref('')
const submitting = ref(false)
const errorMessage = ref('')

async function handleSubmit() {
  errorMessage.value = ''
  const cleanUser = username.value.trim()
  if (!/^[A-Za-z0-9_]{3,30}$/.test(cleanUser)) {
    errorMessage.value = '用户名须为 3～30 位 ASCII 字母、数字或下划线。'
    return
  }
  const cleanEmail = email.value.trim()
  if (!cleanEmail || cleanEmail.length > 254) {
    errorMessage.value = '请输入有效的邮箱地址。'
    return
  }
  const charCount = [...password.value].length
  const byteCount = utf8ByteLength(password.value)
  if (charCount < 8 || byteCount > 72) {
    errorMessage.value = '密码须至少 8 个字符，且不超过 72 UTF-8 字节。'
    return
  }
  const cleanNick = nickname.value.trim()
  if (cleanNick && [...cleanNick].length > 50) {
    errorMessage.value = '昵称最多 50 个字符。'
    return
  }

  submitting.value = true
  try {
    await registerPlayer({
      username: cleanUser,
      email: cleanEmail,
      password: password.value,
      ...(cleanNick ? { nickname: cleanNick } : {}),
    })
    if (auth.isAuthenticated) {
      auth.clearLocalSession()
    }
    showNotice('注册成功，请登录', 'success')
    await router.push('/login')
  } catch (err) {
    errorMessage.value = describeRequestError(err)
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

    <section class="auth" aria-labelledby="register-heading">
      <BrandLogo to="/" />
      <h1 id="register-heading" tabindex="-1">创建账户</h1>
      <p>探索不止一个世界。</p>

      <form @submit.prevent="handleSubmit">
        <div class="field">
          <label for="register-username">用户名</label>
          <input
            id="register-username"
            v-model="username"
            class="input"
            name="username"
            minlength="3"
            maxlength="30"
            pattern="[A-Za-z0-9_]{3,30}"
            autocomplete="username"
            placeholder="3～30 位字母、数字或下划线"
            required
          />
        </div>

        <div class="field">
          <label for="register-email">邮箱</label>
          <input
            id="register-email"
            v-model="email"
            class="input"
            name="email"
            type="email"
            maxlength="254"
            autocomplete="email"
            required
          />
        </div>

        <div class="field">
          <label for="register-nickname">昵称（可选）</label>
          <input
            id="register-nickname"
            v-model="nickname"
            class="input"
            name="nickname"
            maxlength="50"
            placeholder="留空则默认使用用户名"
          />
        </div>

        <div class="field">
          <label for="register-password">密码</label>
          <input
            id="register-password"
            v-model="password"
            class="input"
            name="password"
            type="password"
            autocomplete="new-password"
            placeholder="至少 8 个字符"
            required
          />
        </div>

        <p v-if="errorMessage" class="field-message" role="alert">{{ errorMessage }}</p>

        <button id="register-submit" type="submit" class="btn full" :disabled="submitting">
          {{ submitting ? '正在注册…' : '注册' }}
        </button>
      </form>

      <p class="gap-top">
        已有账号？
        <RouterLink to="/login" class="textlink" style="color: var(--link)">前往登录</RouterLink>
      </p>
    </section>
  </div>
</template>
