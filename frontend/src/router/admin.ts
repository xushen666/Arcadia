// AI 辅助生成（S4.1）：管理后台路由表（S1.4 §6.1 / S2.2 §5.1）。
import type { RouteRecordRaw } from 'vue-router'

// AI 辅助修订（S5.5）：管理页面在导航时加载，商城入口不包含后台 JavaScript。
export const adminRoutes: RouteRecordRaw = {
  path: '/admin',
  component: () => import('../layouts/AdminLayout.vue'),
  meta: { access: 'ADMIN' },
  children: [
    {
      path: '',
      component: () => import('../views/admin/DashboardView.vue'),
      meta: { access: 'ADMIN', title: '运营总览' },
    },
    {
      path: 'games',
      component: () => import('../views/admin/GameManageView.vue'),
      meta: { access: 'ADMIN', title: '商品管理' },
    },
    {
      path: 'games/new',
      component: () => import('../views/admin/GameEditView.vue'),
      meta: { access: 'ADMIN', title: '创建商品' },
    },
    {
      path: 'games/:gameId/edit',
      component: () => import('../views/admin/GameEditView.vue'),
      meta: { access: 'ADMIN', title: '编辑商品' },
    },
    {
      path: 'taxonomy',
      component: () => import('../views/admin/TaxonomyManageView.vue'),
      meta: { access: 'ADMIN', title: '分类标签' },
    },
    {
      path: 'promotions',
      component: () => import('../views/admin/PromotionManageView.vue'),
      meta: { access: 'ADMIN', title: '促销管理' },
    },
    {
      path: 'orders',
      component: () => import('../views/admin/OrderManageView.vue'),
      meta: { access: 'ADMIN', title: '订单管理' },
    },
    {
      path: 'users',
      component: () => import('../views/admin/UserManageView.vue'),
      meta: { access: 'ADMIN', title: '客户管理' },
    },
    {
      path: 'reports',
      component: () => import('../views/admin/SalesReportView.vue'),
      meta: { access: 'ADMIN', title: '统计报表' },
    },
    {
      path: 'activity-logs',
      component: () => import('../views/admin/ActivityLogView.vue'),
      meta: { access: 'ADMIN', title: '行为日志' },
    },
    {
      path: 'email-tasks',
      component: () => import('../views/admin/EmailTaskManageView.vue'),
      meta: { access: 'ADMIN', title: '邮件任务' },
    },
  ],
}
