import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../composables/useAuth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
    { path: '/product/:id', name: 'productDetail', component: () => import('../views/ProductDetailView.vue') },
    { path: '/products', name: 'products', component: () => import('../views/ProductListView.vue'), meta: { requiresAuth: true } },
    { path: '/product/new', name: 'productCreate', component: () => import('../views/ProductEditView.vue'), meta: { requiresAuth: true } },
    { path: '/product/:id/edit', name: 'productEdit', component: () => import('../views/ProductEditView.vue'), meta: { requiresAuth: true } },
    { path: '/ad/create', name: 'adCreate', component: () => import('../views/AdCreateView.vue'), meta: { requiresAuth: true } },
  { path: '/ad/my', name: 'myAds', component: () => import('../views/MyAdsView.vue'), meta: { requiresAuth: true } },
    { path: '/ads', name: 'ads', component: () => import('../views/AdStatView.vue'), meta: { requiresAuth: true } }
  ]
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth === true && !useAuth().isLoggedIn.value) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
