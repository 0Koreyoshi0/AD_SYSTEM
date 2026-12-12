import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../composables/useAuth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
    { path: '/article/:id', name: 'article', component: () => import('../views/ArticleView.vue') },
    { path: '/revenue', name: 'revenue', component: () => import('../views/RevenueView.vue') },
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') }
  ]
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth === true && !useAuth().isLoggedIn.value) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
