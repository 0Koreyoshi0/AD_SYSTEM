import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../composables/useAuth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: () => import('../views/HomeView.vue'), meta: { requiresAuth: true } },
    { path: '/members', name: 'members', component: () => import('../views/MemberView.vue'), meta: { requiresAuth: true } },
    { path: '/audit', name: 'audit', component: () => import('../views/AuditView.vue'), meta: { requiresAuth: true } },
    { path: '/interest', name: 'interest', component: () => import('../views/InterestView.vue'), meta: { requiresAuth: true } },
    { path: '/ads', name: 'ads', component: () => import('../views/AdView.vue'), meta: { requiresAuth: true } },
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
