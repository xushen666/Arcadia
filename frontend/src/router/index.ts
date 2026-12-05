// AI 辅助生成（S3）：只注册已有页面；后台与权限路由在真实业务开发时加入。
import { createRouter, createWebHistory } from 'vue-router'
import StoreLayout from '../layouts/StoreLayout.vue'
import HomeView from '../views/store/HomeView.vue'
import NotFoundView from '../views/error/NotFoundView.vue'

export default createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: StoreLayout,
      children: [
        { path: '', component: HomeView },
        { path: ':pathMatch(.*)*', component: NotFoundView },
      ],
    },
  ],
})
