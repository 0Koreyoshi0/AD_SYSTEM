import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../composables/useAuth'

const routes = [
  { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
  { path: '/register', name: 'register', component: () => import('../views/RegisterView.vue') },
  { path: '/product/:id', name: 'productDetail', component: () => import('../views/ProductDetailView.vue') },
  { path: '/products', name: 'products', component: () => import('../views/ProductListView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } },
  { path: '/product/new', name: 'productCreate', component: () => import('../views/ProductEditView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } },
  { path: '/product/:id/edit', name: 'productEdit', component: () => import('../views/ProductEditView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } },
  { path: '/ad/create', name: 'adCreate', component: () => import('../views/AdCreateView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } },
  { path: '/ad/my', name: 'myAds', component: () => import('../views/MyAdsView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } },
  { path: '/ads', name: 'ads', component: () => import('../views/AdStatView.vue'), meta: { requiresAuth: true, roles: ['MERCHANT'] } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuth()
  if (to.meta.requiresAuth === true && !auth.isLoggedIn.value) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 商家专属页（商品管理 / 广告投放 / 效果看板）：非商家登录直接回商品首页
  const roles = to.meta.roles as string[] | undefined
  if (roles && roles.length > 0 && !auth.hasRole(...roles)) {
    return { name: 'home' }
  }
  return true
})

export default router
