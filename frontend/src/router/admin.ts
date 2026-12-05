// AI 辅助生成（S4.1）：管理后台路由表（S1.4 §6.1 / S2.2 §5.1）。
import type { RouteRecordRaw } from 'vue-router'
import AdminLayout from '../layouts/AdminLayout.vue'
import EmailTaskManageView from '../views/admin/EmailTaskManageView.vue'
import OrderManageView from '../views/admin/OrderManageView.vue'
import UserManageView from '../views/admin/UserManageView.vue'
import GameManageView from '../views/admin/GameManageView.vue'
import GameEditView from '../views/admin/GameEditView.vue'
import TaxonomyManageView from '../views/admin/TaxonomyManageView.vue'
import PromotionManageView from '../views/admin/PromotionManageView.vue'
import DashboardView from '../views/admin/DashboardView.vue'
import SalesReportView from '../views/admin/SalesReportView.vue'
import ActivityLogView from '../views/admin/ActivityLogView.vue'

export const adminRoutes: RouteRecordRaw = {
  path: '/admin',
  component: AdminLayout,
  meta: { access: 'ADMIN' },
  children: [
    {
      path: '',
      component: DashboardView,
      meta: { access: 'ADMIN', title: '运营总览' },
    },
    {
      path: 'games',
      component: GameManageView,
      meta: { access: 'ADMIN', title: '商品管理' },
    },
    {
      path: 'games/new',
      component: GameEditView,
      meta: { access: 'ADMIN', title: '创建商品' },
    },
    {
      path: 'games/:gameId/edit',
      component: GameEditView,
      meta: { access: 'ADMIN', title: '编辑商品' },
    },
    {
      path: 'taxonomy',
      component: TaxonomyManageView,
      meta: { access: 'ADMIN', title: '分类标签' },
    },
    {
      path: 'promotions',
      component: PromotionManageView,
      meta: { access: 'ADMIN', title: '促销管理' },
    },
    {
      path: 'orders',
      component: OrderManageView,
      meta: { access: 'ADMIN', title: '订单管理' },
    },
    {
      path: 'users',
      component: UserManageView,
      meta: { access: 'ADMIN', title: '客户管理' },
    },
    {
      path: 'reports',
      component: SalesReportView,
      meta: { access: 'ADMIN', title: '统计报表' },
    },
    {
      path: 'activity-logs',
      component: ActivityLogView,
      meta: { access: 'ADMIN', title: '行为日志' },
    },
    {
      path: 'email-tasks',
      component: EmailTaskManageView,
      meta: { access: 'ADMIN', title: '邮件任务' },
    },
  ],
}
