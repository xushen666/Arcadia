// AI 辅助生成（S4.1）：管理后台路由表（S1.4 §6.1 / S2.2 §5.1）。
import type { RouteRecordRaw } from 'vue-router'
import AdminLayout from '../layouts/AdminLayout.vue'
import UserManageView from '../views/admin/UserManageView.vue'
import PendingStageView from '../views/common/PendingStageView.vue'

export const adminRoutes: RouteRecordRaw = {
  path: '/admin',
  component: AdminLayout,
  meta: { access: 'ADMIN' },
  children: [
    {
      path: '',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '运营总览', stage: 'S4.6 · 运营管理' },
    },
    {
      path: 'games',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '商品管理', stage: 'S4.2 · 游戏目录' },
    },
    {
      path: 'games/new',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '创建商品', stage: 'S4.2 · 游戏目录' },
    },
    {
      path: 'games/:gameId/edit',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '编辑商品', stage: 'S4.2 · 游戏目录' },
    },
    {
      path: 'taxonomy',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '分类标签', stage: 'S4.2 · 游戏目录' },
    },
    {
      path: 'promotions',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '促销管理', stage: 'S4.2 · 游戏目录' },
    },
    {
      path: 'orders',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '订单管理', stage: 'S4.4 · 交易中心' },
    },
    {
      path: 'users',
      component: UserManageView,
      meta: { access: 'ADMIN', title: '客户管理' },
    },
    {
      path: 'reports',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '统计报表', stage: 'S4.6 · 运营管理' },
    },
    {
      path: 'activity-logs',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '行为日志', stage: 'S4.6 · 运营管理' },
    },
    {
      path: 'email-tasks',
      component: PendingStageView,
      meta: { access: 'ADMIN', title: '邮件任务', stage: 'S4.5 · 通知中心' },
    },
  ],
}
