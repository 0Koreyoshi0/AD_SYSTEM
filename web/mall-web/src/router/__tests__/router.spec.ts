import { beforeEach, describe, expect, it } from 'vitest'
import router from '../index'
import { useAuth } from '../../composables/useAuth'

function loginAs(role: string): void {
  useAuth().save('test-token', { mid: 1, role, name: role.toLowerCase(), uid: 'U100001' })
}

describe('router 商家专属页角色守卫', () => {
  beforeEach(async () => {
    useAuth().logout()
    await router.push('/login')
  })

  it('消费者登录_访问我的商品_重定向到首页', async () => {
    loginAs('CONSUMER')
    await router.push('/products')
    expect(router.currentRoute.value.name).toBe('home')
  })

  it('消费者登录_访问发布广告_重定向到首页', async () => {
    loginAs('CONSUMER')
    await router.push('/ad/create')
    expect(router.currentRoute.value.name).toBe('home')
  })

  it('商家登录_访问我的商品_正常进入', async () => {
    loginAs('MERCHANT')
    await router.push('/products')
    expect(router.currentRoute.value.name).toBe('products')
  })

  it('未登录_访问我的商品_重定向到登录页', async () => {
    await router.push('/products')
    expect(router.currentRoute.value.name).toBe('login')
  })
})
