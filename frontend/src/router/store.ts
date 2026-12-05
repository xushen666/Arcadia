// AI 辅助生成（S4.1）：商城及个人中心路由表（S1.4 §6.1 / S2.2 §4.1）。
import type { RouteRecordRaw } from 'vue-router'
import StoreLayout from '../layouts/StoreLayout.vue'
import ForbiddenView from '../views/error/ForbiddenView.vue'
import NotFoundView from '../views/error/NotFoundView.vue'
import HomeView from '../views/store/HomeView.vue'
import BrowseView from '../views/store/BrowseView.vue'
import GameDetailView from '../views/store/GameDetailView.vue'
import LibraryView from '../views/store/LibraryView.vue'
import LibraryDetailView from '../views/store/LibraryDetailView.vue'
import WishlistView from '../views/store/WishlistView.vue'
import CartView from '../views/store/CartView.vue'
import CheckoutView from '../views/store/CheckoutView.vue'
import OrdersView from '../views/store/OrdersView.vue'
import OrderDetailView from '../views/store/OrderDetailView.vue'
import ProfileView from '../views/store/ProfileView.vue'

export const storeRoutes: RouteRecordRaw = {
  path: '/',
  component: StoreLayout,
  children: [
    { path: '', component: HomeView, meta: { access: 'PUBLIC', title: '发现' } },
    {
      path: 'browse',
      component: BrowseView,
      meta: { access: 'PUBLIC', title: '浏览游戏' },
    },
    {
      path: 'games/:gameId',
      component: GameDetailView,
      meta: { access: 'PUBLIC', title: '游戏详情' },
    },
    {
      path: 'cart',
      component: CartView,
      meta: { access: 'PLAYER', title: '我的购物车' },
    },
    {
      path: 'checkout',
      component: CheckoutView,
      meta: { access: 'PLAYER', title: '确认订单' },
    },
    {
      path: 'orders',
      component: OrdersView,
      meta: { access: 'PLAYER', title: '我的订单' },
    },
    {
      path: 'orders/:orderNo',
      component: OrderDetailView,
      meta: { access: 'PLAYER', title: '订单详情' },
    },
    {
      path: 'library',
      component: LibraryView,
      meta: { access: 'PLAYER', title: '我的游戏库' },
    },
    {
      path: 'library/:gameId',
      component: LibraryDetailView,
      meta: { access: 'PLAYER', title: '已购游戏详情' },
    },
    {
      path: 'wishlist',
      component: WishlistView,
      meta: { access: 'PLAYER', title: '愿望单' },
    },
    { path: 'profile', component: ProfileView, meta: { access: 'AUTH', title: '个人资料' } },
    { path: '403', component: ForbiddenView, meta: { access: 'PUBLIC', title: '没有访问权限' } },
    { path: ':pathMatch(.*)*', component: NotFoundView, meta: { access: 'PUBLIC', title: '页面不存在' } },
  ],
}
