import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuth } from '../composables/useAuth'

/** 每个角色的默认首页：越权访问时按角色回落到「自己的家」。 */
const HOME_BY_ROLE: Record<string, string> = {
  ADMIN: 'home',
  ADVERTISER: 'my-ads',
  PUBLISHER: 'my-slots'
}

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    component: () => import('../views/HomeView.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/audit',
    name: 'audit',
    component: () => import('../views/AuditView.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/members',
    name: 'members',
    component: () => import('../views/MemberView.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/interest',
    name: 'interest',
    component: () => import('../views/InterestView.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/ads',
    name: 'ads',
    component: () => import('../views/AdView.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/advertiser/ads',
    name: 'my-ads',
    component: () => import('../views/advertiser/MyAdsView.vue'),
    meta: { requiresAuth: true, roles: ['ADVERTISER'] }
  },
  {
    path: '/advertiser/placement',
    name: 'placement',
    component: () => import('../views/advertiser/PlacementView.vue'),
    meta: { requiresAuth: true, roles: ['ADVERTISER'] }
  },
  {
    path: '/advertiser/stat',
    name: 'advertiser-stat',
    component: () => import('../views/advertiser/MyStatView.vue'),
    meta: { requiresAuth: true, roles: ['ADVERTISER'] }
  },
  {
    path: '/publisher/slots',
    name: 'my-slots',
    component: () => import('../views/publisher/MySlotsView.vue'),
    meta: { requiresAuth: true, roles: ['PUBLISHER'] }
  },
  {
    path: '/publisher/stat',
    name: 'publisher-stat',
    component: () => import('../views/publisher/PublisherStatView.vue'),
    meta: { requiresAuth: true, roles: ['PUBLISHER'] }
  },
  {
    path: '/publisher/settlement',
    name: 'settlement',
    component: () => import('../views/publisher/SettlementView.vue'),
    meta: { requiresAuth: true, roles: ['PUBLISHER'] }
  },
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') }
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
  const roles = to.meta.roles as string[] | undefined
  if (roles && roles.length > 0 && !auth.hasRole(...roles)) {
    return { name: HOME_BY_ROLE[auth.role.value] ?? 'login' }
  }
  return true
})

export default router
