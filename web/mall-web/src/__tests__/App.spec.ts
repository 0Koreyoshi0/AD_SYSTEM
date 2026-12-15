import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { reactive } from 'vue'

/** 登录态桩：每个用例按需改 role / isLoggedIn。 */
const authState = reactive({
  isLoggedIn: false,
  role: '',
  name: '未登录用户',
  uid: ''
})

vi.mock('../composables/useAuth', () => ({
  useAuth: () => ({
    isLoggedIn: { get value() { return authState.isLoggedIn } },
    user: { get value() { return { name: authState.name, role: authState.role, uid: authState.uid } } },
    logout: () => {},
    role: { get value() { return authState.role } },
    hasRole: (...roles: string[]) => roles.includes(authState.role)
  })
}))

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: () => {} }),
  RouterLink: { props: ['to'], template: '<a class="link"><slot /></a>' },
  RouterView: { template: '<div class="view" />' }
}))

import App from '../App.vue'

const stubs = {
  'el-container': { template: '<div><slot /></div>' },
  'el-header': { template: '<header><slot /></header>' },
  'el-main': { template: '<main><slot /></main>' },
  'el-button': { template: '<button><slot /></button>' }
}

function mountApp() {
  return mount(App, { global: { stubs } })
}

function navTexts(wrapper: ReturnType<typeof mountApp>): string[] {
  return wrapper.findAll('.nav .link').map((a) => a.text().trim())
}

describe('App 顶部导航', () => {
  beforeEach(() => {
    authState.isLoggedIn = false
    authState.role = ''
    authState.name = '未登录用户'
    authState.uid = ''
  })

  it('App_未登录_顶部导航只有商品', () => {
    const wrapper = mountApp()
    expect(navTexts(wrapper)).toEqual(['商品'])
  })

  it('App_消费者登录_顶部导航只有商品', () => {
    authState.isLoggedIn = true
    authState.role = 'CONSUMER'
    authState.name = 'consumer1'
    authState.uid = 'U100001'
    const wrapper = mountApp()
    expect(navTexts(wrapper)).toEqual(['商品'])
  })

  it('App_商家登录_顶部导航保留五个入口', () => {
    authState.isLoggedIn = true
    authState.role = 'MERCHANT'
    authState.name = 'malladmin'
    const wrapper = mountApp()
    expect(navTexts(wrapper)).toEqual(['商品', '我的商品', '发布广告', '我的广告', '效果看板'])
  })
})
