import { beforeEach, describe, expect, it } from 'vitest'
import router from '../index'
import { useAuth } from '../../composables/useAuth'

function loginAs(role: string): void {
  useAuth().save('test-token', { mid: 2, role, name: role, uid: 'U100001' })
}

describe('router 角色化', () => {
  beforeEach(async () => {
    useAuth().logout()
    await router.push('/login')
  })

  it('广告主登录_访问会员管理_重定向到我的广告', async () => {
    loginAs('ADVERTISER')
    await router.push('/members')
    expect(router.currentRoute.value.name).toBe('my-ads')
  })

  it('媒体登录_访问审核队列_重定向到我的广告位', async () => {
    loginAs('PUBLISHER')
    await router.push('/audit')
    expect(router.currentRoute.value.name).toBe('my-slots')
  })

  it('管理员登录_访问审核队列_正常进入', async () => {
    loginAs('ADMIN')
    await router.push('/audit')
    expect(router.currentRoute.value.name).toBe('audit')
  })

  it('广告主登录_访问投放配置_可见', async () => {
    loginAs('ADVERTISER')
    await router.push('/advertiser/placement')
    expect(router.currentRoute.value.name).toBe('placement')
  })

  it('媒体登录_访问结算单_可见', async () => {
    loginAs('PUBLISHER')
    await router.push('/publisher/settlement')
    expect(router.currentRoute.value.name).toBe('settlement')
  })
})
