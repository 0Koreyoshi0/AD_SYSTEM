import { computed, ref } from 'vue'
import { clearToken, getToken, setToken } from '../api/request'

/** 站点本地登录态：JWT + 展示用用户信息（mid / role / name / 全局 uid）。 */
export interface AuthUser {
  mid: number
  role: string
  name: string
  uid: string
  /** 绑定的电商全局 UID；空串表示未绑定（点广告要去电商站登录完成绑定）。 */
  boundUid?: string
}

const USER_KEY = 'adput.user'

function readUser(): AuthUser | null {
  try {
    const raw = sessionStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as AuthUser) : null
  } catch {
    return null
  }
}

const userRef = ref<AuthUser | null>(readUser())
const tokenRef = ref(getToken())

export function useAuth() {
  const isLoggedIn = computed(() => tokenRef.value !== '')
  const role = computed(() => userRef.value?.role ?? '')
  const uid = computed(() => userRef.value?.uid ?? '')

  function save(token: string, user: AuthUser): void {
    setToken(token)
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
    tokenRef.value = token
    userRef.value = user
  }

  function logout(): void {
    clearToken()
    sessionStorage.removeItem(USER_KEY)
    tokenRef.value = ''
    userRef.value = null
  }

  function hasRole(...roles: string[]): boolean {
    return roles.includes(role.value)
  }

  return { token: tokenRef, user: userRef, isLoggedIn, role, uid, save, logout, hasRole }
}
