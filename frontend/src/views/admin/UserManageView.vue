<!-- AI 辅助生成（S4.1）：后台客户管理视图（A07 / API-09～11，列表筛选 + 详情抽屉 + 启用/禁用）。 -->
<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { describeRequestError } from '../../api/request'
import { fetchAdminUserDetail, fetchAdminUsers, updateAdminUserStatus } from '../../api/user'
import type { PageResult } from '../../types/common'
import type { AdminUser, UserStatus } from '../../types/user'
import { formatDateTime, toUtcIsoOrUndefined } from '../../utils/format'
import { showNotice } from '../../utils/notify'

const route = useRoute()
const router = useRouter()

const keyword = ref('')
const statusFilter = ref<'' | UserStatus>('')
const startLocal = ref('')
const endLocal = ref('')
const sortBy = ref<'CREATED_AT' | 'LAST_LOGIN_AT'>('CREATED_AT')
const page = ref(1)
const pageSize = ref(20)

const loading = ref(false)
const errorText = ref('')
const pageData = ref<PageResult<AdminUser> | null>(null)

const detailDrawerOpen = ref(false)
const detailLoading = ref(false)
const detailUser = ref<AdminUser | null>(null)
const detailError = ref('')
let detailRequest = 0

const confirmTarget = ref<{ user: AdminUser; nextStatus: UserStatus } | null>(null)
const statusUpdating = ref(false)

function syncFromRoute() {
  keyword.value = typeof route.query.keyword === 'string' ? route.query.keyword : ''
  const st = route.query.status
  statusFilter.value = st === 'ACTIVE' || st === 'DISABLED' ? st : ''
  startLocal.value = typeof route.query.startLocal === 'string' ? route.query.startLocal : ''
  endLocal.value = typeof route.query.endLocal === 'string' ? route.query.endLocal : ''
  sortBy.value = route.query.sortBy === 'LAST_LOGIN_AT' ? 'LAST_LOGIN_AT' : 'CREATED_AT'
  const parsedPage = Number(route.query.page || 1)
  page.value = Number.isInteger(parsedPage) && parsedPage >= 1 ? parsedPage : 1
  const parsedSize = Number(route.query.pageSize || 20)
  pageSize.value = Number.isInteger(parsedSize) && parsedSize >= 1 && parsedSize <= 100 ? parsedSize : 20
}

async function loadUsers() {
  loading.value = true
  errorText.value = ''
  const startAt = toUtcIsoOrUndefined(startLocal.value)
  const endAt = toUtcIsoOrUndefined(endLocal.value)
  if (startAt && endAt && Date.parse(startAt) >= Date.parse(endAt)) {
    loading.value = false
    errorText.value = '结束时间必须晚于开始时间。'
    return
  }
  try {
    pageData.value = await fetchAdminUsers({
      keyword: keyword.value.trim() || undefined,
      status: statusFilter.value || undefined,
      startAt,
      endAt,
      page: page.value,
      pageSize: pageSize.value,
      sortBy: sortBy.value,
    })
  } catch (err) {
    errorText.value = describeRequestError(err)
  } finally {
    loading.value = false
  }
}

watch(
  () => route.query,
  () => {
    syncFromRoute()
    void loadUsers()
  },
  { immediate: true },
)

function applyFilters() {
  const nextQuery: Record<string, string> = {}
  if (keyword.value.trim()) nextQuery.keyword = keyword.value.trim()
  if (statusFilter.value) nextQuery.status = statusFilter.value
  if (startLocal.value.trim()) nextQuery.startLocal = startLocal.value.trim()
  if (endLocal.value.trim()) nextQuery.endLocal = endLocal.value.trim()
  if (sortBy.value !== 'CREATED_AT') nextQuery.sortBy = sortBy.value
  if (pageSize.value !== 20) nextQuery.pageSize = String(pageSize.value)
  void router.push({ path: '/admin/users', query: nextQuery })
}

function resetFilters() {
  void router.push({ path: '/admin/users' })
}

function changePage(nextPage: number) {
  const nextQuery: Record<string, string> = {}
  for (const [k, v] of Object.entries(route.query)) {
    if (typeof v === 'string') nextQuery[k] = v
  }
  if (nextPage > 1) nextQuery.page = String(nextPage)
  else delete nextQuery.page
  void router.push({ path: '/admin/users', query: nextQuery })
}

async function openUserDetail(userId: string) {
  const request = ++detailRequest
  confirmTarget.value = null
  detailDrawerOpen.value = true
  detailLoading.value = true
  detailError.value = ''
  detailUser.value = null
  try {
    const user = await fetchAdminUserDetail(userId)
    if (request === detailRequest) detailUser.value = user
  } catch (err) {
    if (request === detailRequest) detailError.value = describeRequestError(err)
  } finally {
    if (request === detailRequest) detailLoading.value = false
  }
}

function openStatusConfirm(user: AdminUser) {
  closeDrawers()
  confirmTarget.value = {
    user,
    nextStatus: user.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE',
  }
}

async function confirmStatusChange() {
  if (!confirmTarget.value) return
  const { user, nextStatus } = confirmTarget.value
  statusUpdating.value = true
  try {
    const updated = await updateAdminUserStatus(user.id, { status: nextStatus })
    confirmTarget.value = null
    showNotice(updated.status === 'ACTIVE' ? '客户已启用' : '客户已禁用', 'success')
    await loadUsers()
  } catch (err) {
    showNotice(describeRequestError(err), 'error')
  } finally {
    statusUpdating.value = false
  }
}

function closeDrawers() {
  detailRequest++
  detailDrawerOpen.value = false
  confirmTarget.value = null
}

function handleEscape(event: KeyboardEvent) {
  if (event.key === 'Escape' && (detailDrawerOpen.value || confirmTarget.value)) {
    closeDrawers()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleEscape)
})

onBeforeUnmount(() => {
  detailRequest++
  window.removeEventListener('keydown', handleEscape)
})
</script>

<template>
  <div class="titlebar">
    <div>
      <h1 tabindex="-1">客户管理</h1>
      <p class="gap-top">查询注册玩家账户状态、登录记录并执行启用或禁用控制。</p>
    </div>
  </div>

  <form class="filters-row" @submit.prevent="applyFilters">
    <label>
      用户名 / 昵称 / 邮箱
      <input
        v-model="keyword"
        class="input"
        type="search"
        maxlength="100"
        placeholder="输入关键词"
      />
    </label>

    <label>
      状态
      <select v-model="statusFilter" aria-label="状态">
        <option value="">全部</option>
        <option value="ACTIVE">正常</option>
        <option value="DISABLED">已禁用</option>
      </select>
    </label>

    <label>
      开始时间
      <input v-model="startLocal" class="input" type="datetime-local" />
    </label>

    <label>
      结束时间（不含）
      <input v-model="endLocal" class="input" type="datetime-local" />
    </label>

    <label>
      排序
      <select v-model="sortBy" aria-label="排序">
        <option value="CREATED_AT">最近注册</option>
        <option value="LAST_LOGIN_AT">最近登录</option>
      </select>
    </label>

    <button type="submit" class="btn">查询</button>
    <button type="button" class="btn secondary" @click="resetFilters">重置</button>
  </form>

  <div v-if="errorText" class="note" role="alert" style="color: var(--field-error)">
    {{ errorText }}
  </div>

  <div v-if="loading" class="panel">
    <p>正在加载客户列表…</p>
  </div>

  <template v-else-if="pageData">
    <div class="table-wrap">
      <table>
        <thead>
          <tr>
            <th scope="col">用户名</th>
            <th scope="col">昵称</th>
            <th scope="col">邮箱</th>
            <th scope="col">状态</th>
            <th scope="col">注册时间</th>
            <th scope="col">最近登录</th>
            <th scope="col">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="!pageData.items.length">
            <td colspan="7"><p>暂无匹配记录</p></td>
          </tr>
          <tr v-for="item in pageData.items" :key="item.id">
            <td>{{ item.username }}</td>
            <td>{{ item.nickname }}</td>
            <td>{{ item.email }}</td>
            <td>
              <span class="pill" :class="item.status === 'ACTIVE' ? 'good' : 'warn'">
                {{ item.status === 'ACTIVE' ? '正常' : '已禁用' }}
              </span>
            </td>
            <td>{{ formatDateTime(item.createdAt) }}</td>
            <td>{{ formatDateTime(item.lastLoginAt) }}</td>
            <td>
              <div class="table-actions">
                <button type="button" class="textlink" @click="openUserDetail(item.id)">
                  查看详情
                </button>
                <button type="button" class="textlink" @click="openStatusConfirm(item)">
                  {{ item.status === 'ACTIVE' ? '禁用' : '启用' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="toolbar pager" aria-label="分页">
      <span>
        共 {{ pageData.total }} 名玩家 ·
        {{ pageData.totalPages ? `第 ${pageData.page} / ${pageData.totalPages} 页` : '0 页' }}
      </span>
      <div class="inline">
        <button
          type="button"
          class="btn secondary"
          :disabled="pageData.page <= 1"
          @click="changePage(pageData.page - 1)"
        >
          上一页
        </button>
        <button
          type="button"
          class="btn secondary"
          :disabled="pageData.page >= pageData.totalPages"
          @click="changePage(pageData.page + 1)"
        >
          下一页
        </button>
      </div>
    </div>
  </template>

  <!-- 客户详情抽屉 -->
  <div v-if="detailDrawerOpen" class="scrim" @click.self="closeDrawers">
    <aside class="drawer" role="dialog" aria-modal="true" aria-labelledby="user-drawer-title">
      <div class="drawer-head">
        <h2 id="user-drawer-title">客户详情</h2>
        <button type="button" class="close" aria-label="关闭" @click="closeDrawers">×</button>
      </div>

      <p v-if="detailLoading">正在加载客户详情…</p>
      <p v-else-if="detailError" class="field-message" role="alert">{{ detailError }}</p>
      <template v-else-if="detailUser">
        <div class="fact"><span>客户 ID</span><span>{{ detailUser.id }}</span></div>
        <div class="fact"><span>用户名</span><span>{{ detailUser.username }}</span></div>
        <div class="fact"><span>昵称</span><span>{{ detailUser.nickname }}</span></div>
        <div class="fact"><span>邮箱</span><span>{{ detailUser.email }}</span></div>
        <div class="fact">
          <span>状态</span>
          <span>
            <span class="pill" :class="detailUser.status === 'ACTIVE' ? 'good' : 'warn'">
              {{ detailUser.status === 'ACTIVE' ? '正常' : '已禁用' }}
            </span>
          </span>
        </div>
        <div class="fact"><span>注册时间</span><span>{{ formatDateTime(detailUser.createdAt) }}</span></div>
        <div class="fact"><span>最近登录</span><span>{{ formatDateTime(detailUser.lastLoginAt) }}</span></div>
        <div class="fact"><span>最近更新</span><span>{{ formatDateTime(detailUser.updatedAt) }}</span></div>

        <div class="component-row gap-top">
          <RouterLink :to="{ path: '/admin/orders', query: { userId: detailUser.id } }" class="btn secondary">
            订单记录
          </RouterLink>
          <RouterLink
            :to="{ path: '/admin/activity-logs', query: { userId: detailUser.id, actionType: 'PURCHASE' } }"
            class="btn secondary"
          >
            购买日志
          </RouterLink>
          <RouterLink
            :to="{ path: '/admin/activity-logs', query: { userId: detailUser.id, actionType: 'VIEW' } }"
            class="btn secondary"
          >
            浏览日志
          </RouterLink>
        </div>
      </template>
    </aside>
  </div>

  <!-- 状态变更确认抽屉 -->
  <div v-if="confirmTarget" class="scrim" @click.self="closeDrawers">
    <aside class="drawer" role="dialog" aria-modal="true" aria-labelledby="confirm-status-title">
      <div class="drawer-head">
        <h2 id="confirm-status-title">
          确认{{ confirmTarget.nextStatus === 'DISABLED' ? '禁用' : '启用' }}客户
        </h2>
        <button type="button" class="close" aria-label="关闭" @click="closeDrawers">×</button>
      </div>
      <p class="note">
        确认将客户「{{ confirmTarget.user.username }}」设为{{
          confirmTarget.nextStatus === 'DISABLED' ? '已禁用（其当前已签发令牌将立即失效）' : '正常状态'
        }}？
      </p>
      <div class="component-row gap-top">
        <button type="button" class="btn secondary" :disabled="statusUpdating" @click="closeDrawers">
          取消
        </button>
        <button type="button" class="btn" :disabled="statusUpdating" @click="confirmStatusChange">
          {{ statusUpdating ? '处理中…' : '确认执行' }}
        </button>
      </div>
    </aside>
  </div>
</template>
