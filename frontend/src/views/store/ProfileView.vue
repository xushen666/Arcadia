<!-- AI 辅助生成（S4.1）：个人资料、头像与密码管理页面（P11 / API-04～08，权限 AUTH）。 -->
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { describeRequestError, extractApiError } from '../../api/request'
import {
  changeMyPassword,
  deleteMyAvatar,
  fetchMyProfile,
  updateMyProfile,
  uploadMyAvatar,
} from '../../api/user'
import { useAuthStore } from '../../stores/auth'
import type { UserProfile } from '../../types/user'
import { formatDateTime, utf8ByteLength } from '../../utils/format'
import { showNotice } from '../../utils/notify'

const auth = useAuthStore()
const router = useRouter()

const loading = ref(true)
const loadError = ref('')
const profile = ref<UserProfile | null>(null)
const avatarBroken = ref(false)

const nickname = ref('')
const savingNickname = ref(false)
const nicknameError = ref('')

const avatarBusy = ref(false)
const avatarMessage = ref('')
const fileInputRef = ref<HTMLInputElement | null>(null)

const oldPassword = ref('')
const newPassword = ref('')
const changingPassword = ref(false)
const passwordError = ref('')

const avatarInitial = computed(() => {
  const name = profile.value?.nickname || profile.value?.username || 'U'
  return name.charAt(0).toUpperCase()
})

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  const activeToken = auth.token
  try {
    const data = await fetchMyProfile()
    if (!activeToken || auth.token !== activeToken) return
    profile.value = data
    nickname.value = data.nickname
    avatarBroken.value = false
    auth.applyUpdatedProfile(data, activeToken)
  } catch (err) {
    loadError.value = describeRequestError(err)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadProfile()
})

async function handleSaveNickname() {
  nicknameError.value = ''
  const trimmed = nickname.value.trim()
  const count = [...trimmed].length
  if (count < 1 || count > 50) {
    nicknameError.value = '请输入 1～50 个字符的昵称。'
    return
  }

  savingNickname.value = true
  const activeToken = auth.token
  try {
    const updated = await updateMyProfile({ nickname: trimmed })
    if (!activeToken || auth.token !== activeToken) return
    profile.value = updated
    nickname.value = updated.nickname
    auth.applyUpdatedProfile(updated, activeToken)
    showNotice('昵称已保存', 'success')
  } catch (err) {
    nicknameError.value = describeRequestError(err)
  } finally {
    savingNickname.value = false
  }
}

async function handleAvatarSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  avatarMessage.value = ''
  if (file.size > 2 * 1024 * 1024) {
    avatarMessage.value = '头像文件不能超过 2 MiB。'
    return
  }

  avatarBusy.value = true
  const activeToken = auth.token
  try {
    const res = await uploadMyAvatar(file)
    if (!activeToken || auth.token !== activeToken) return
    avatarBroken.value = false
    if (profile.value) {
      profile.value = { ...profile.value, avatarUrl: res.avatarUrl }
    }
    auth.applyUpdatedAvatar(res.avatarUrl, activeToken)
    showNotice('头像已更新', 'success')
  } catch (err) {
    avatarMessage.value = describeRequestError(err)
  } finally {
    avatarBusy.value = false
  }
}

async function handleRemoveAvatar() {
  if (!profile.value?.avatarUrl) return
  avatarMessage.value = ''
  avatarBusy.value = true
  const activeToken = auth.token
  try {
    await deleteMyAvatar()
    if (!activeToken || auth.token !== activeToken) return
    if (profile.value) {
      profile.value = { ...profile.value, avatarUrl: null }
    }
    auth.applyUpdatedAvatar(null, activeToken)
    showNotice('头像已移除', 'success')
  } catch (err) {
    avatarMessage.value = describeRequestError(err)
  } finally {
    avatarBusy.value = false
  }
}

async function handleChangePassword() {
  passwordError.value = ''
  if (!oldPassword.value || !newPassword.value) {
    passwordError.value = '请填写当前密码和新密码。'
    return
  }
  if (oldPassword.value === newPassword.value) {
    passwordError.value = '新密码不能与当前密码相同。'
    return
  }
  if ([...newPassword.value].length < 8 || utf8ByteLength(newPassword.value) > 72) {
    passwordError.value = '新密码须至少 8 个字符且不超过 72 UTF-8 字节。'
    return
  }

  changingPassword.value = true
  const activeToken = auth.token
  try {
    await changeMyPassword({
      oldPassword: oldPassword.value,
      newPassword: newPassword.value,
    })
    if (!activeToken || auth.token !== activeToken) return
    // 密码修改成功后立即清除当前 JWT 并引导重新登录（S1.3 API-06）
    auth.clearLocalSession()
    showNotice('密码已修改，请使用新密码重新登录', 'success')
    await router.replace({ path: '/login', query: { redirect: '/profile' } })
  } catch (err) {
    const info = extractApiError(err)
    if (info.code === 'PASSWORD_MISMATCH') {
      passwordError.value = '当前密码不正确。'
    } else {
      passwordError.value = describeRequestError(err)
    }
  } finally {
    changingPassword.value = false
  }
}
</script>

<template>
  <div class="titlebar">
    <div>
      <h1 tabindex="-1">个人资料</h1>
      <p class="gap-top">管理账户显示昵称、头像及登录安全设置。</p>
    </div>
    <span v-if="profile" class="pill">
      {{ profile.role === 'ADMIN' ? '管理员账户' : '玩家账户' }}
    </span>
  </div>

  <div v-if="loading" class="panel">
    <p>正在加载个人资料…</p>
  </div>

  <div v-else-if="loadError" class="status-box error" role="alert">
    <h3>无法加载个人资料</h3>
    <p>{{ loadError }}</p>
    <button type="button" class="btn secondary gap-top" @click="loadProfile">重试</button>
  </div>

  <div v-else-if="profile" class="panel form">
    <div class="inline">
      <span class="avatar" style="width: 52px; height: 52px; font-size: 18px">
        <img
          v-if="profile.avatarUrl && !avatarBroken"
          :src="profile.avatarUrl"
          alt="当前头像"
          @error="avatarBroken = true"
        />
        <span v-else>{{ avatarInitial }}</span>
      </span>

      <label class="btn secondary" for="avatar-file-input">
        {{ avatarBusy ? '处理中…' : '更换头像' }}
      </label>
      <input
        id="avatar-file-input"
        ref="fileInputRef"
        type="file"
        accept="image/jpeg,image/png,image/webp"
        :disabled="avatarBusy"
        style="position: absolute; width: 1px; height: 1px; opacity: 0; overflow: hidden"
        @change="handleAvatarSelected"
      />
      <button
        type="button"
        class="textlink"
        :disabled="!profile.avatarUrl || avatarBusy"
        @click="handleRemoveAvatar"
      >
        移除头像
      </button>
    </div>
    <p class="tiny">支持 JPEG、PNG、WebP，最大 2 MiB，单边不超过 2048 像素。</p>
    <p v-if="avatarMessage" class="field-message" role="alert">{{ avatarMessage }}</p>

    <form class="form" @submit.prevent="handleSaveNickname">
      <div class="field">
        <label for="profile-username">用户名</label>
        <input id="profile-username" class="input" :value="profile.username" readonly />
      </div>
      <div class="field">
        <label for="profile-email">邮箱</label>
        <input id="profile-email" class="input" :value="profile.email" readonly />
      </div>
      <div class="field">
        <label for="profile-nickname">昵称</label>
        <input
          id="profile-nickname"
          v-model="nickname"
          name="nickname"
          class="input"
          maxlength="50"
          required
        />
      </div>
      <div class="fact" style="padding: 8px 0">
        <span>注册时间</span>
        <span>{{ formatDateTime(profile.createdAt) }}</span>
      </div>
      <div class="fact" style="padding: 8px 0; border-bottom: 0">
        <span>最近登录</span>
        <span>{{ formatDateTime(profile.lastLoginAt) }}</span>
      </div>

      <p v-if="nicknameError" class="field-message" role="alert">{{ nicknameError }}</p>
      <div>
        <button id="save-nickname-btn" type="submit" class="btn" :disabled="savingNickname">
          {{ savingNickname ? '正在保存…' : '保存昵称' }}
        </button>
      </div>
    </form>

    <hr style="border: 0; border-top: 1px solid var(--line); width: 100%" />

    <h2>修改密码</h2>
    <form class="form" @submit.prevent="handleChangePassword">
      <div class="field">
        <label for="old-password">当前密码</label>
        <input
          id="old-password"
          v-model="oldPassword"
          name="oldPassword"
          class="input"
          type="password"
          autocomplete="current-password"
          required
        />
      </div>
      <div class="field">
        <label for="new-password">新密码</label>
        <input
          id="new-password"
          v-model="newPassword"
          name="newPassword"
          class="input"
          type="password"
          autocomplete="new-password"
          placeholder="至少 8 个字符，修改后需重新登录"
          required
        />
      </div>

      <p v-if="passwordError" class="field-message" role="alert">{{ passwordError }}</p>
      <div>
        <button id="change-password-btn" type="submit" class="btn secondary" :disabled="changingPassword">
          {{ changingPassword ? '正在提交…' : '修改密码' }}
        </button>
      </div>
    </form>
  </div>
</template>
