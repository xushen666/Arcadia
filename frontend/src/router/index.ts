// AI 辅助生成（S3/S4.1）：应用路由主配置（认证独立布局 + 商城双层布局 + 后台管理布局）。
import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/auth/LoginView.vue'
import RegisterView from '../views/auth/RegisterView.vue'
import { adminRoutes } from './admin'
import { installRouterGuards } from './guard'
import { storeRoutes } from './store'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/login', component: LoginView, meta: { access: 'PUBLIC', title: '登录' } },
    { path: '/register', component: RegisterView, meta: { access: 'PUBLIC', title: '注册' } },
    adminRoutes,
    storeRoutes,
  ],
})

installRouterGuards(router)

export default router
