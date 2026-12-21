import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

const { mockPublicProducts } = vi.hoisted(() => ({
  mockPublicProducts: vi.fn(async () => ({
    records: [
      { id: 1, name: '旗舰手机 Pro 12+256G', categoryId: 4, keywords: '手机,旗舰', price: 4999, coverUrl: 'https://picsum.photos/seed/p1/400/400', status: 1 },
      { id: 3, name: '纯棉短袖 T 恤', categoryId: 6, keywords: 'T恤,纯棉', price: 79, coverUrl: 'https://picsum.photos/seed/p3/400/400', status: 1 }
    ],
    total: 2,
    page: 1,
    size: 12
  }))
}))

vi.mock('../../api/mall', () => ({
  publicProducts: (...args: unknown[]) => mockPublicProducts(...(args as [])),
  categories: vi.fn(async () => []),
  publicProduct: vi.fn(async () => undefined)
}))

import HomeView from '../HomeView.vue'

const stubs = {
  'el-empty': { props: ['description'], template: '<div class="el-empty">{{ description }}</div>' },
  RouterLink: { props: ['to'], template: '<a><slot /></a>' }
}

function mountHome() {
  return mount(HomeView, { global: { stubs, directives: { loading: () => {} } } })
}

describe('HomeView（电商站）', () => {
  it('首屏_默认加载第一页商品并展示商品卡片', async () => {
    mockPublicProducts.mockClear()
    const wrapper = mountHome()
    await flushPromises()

    expect(mockPublicProducts).toHaveBeenCalledWith(1, 12, '')
    expect(wrapper.findAll('.card')).toHaveLength(2)
    expect(wrapper.find('.card .name').text()).toBe('旗舰手机 Pro 12+256G')
  })

  it('搜索_提交关键字后带关键字重新查询并显示结果条数', async () => {
    mockPublicProducts.mockClear()
    const wrapper = mountHome()
    await flushPromises()

    await wrapper.find('.search-input').setValue(' 手机 ')
    await wrapper.find('.search').trigger('submit')
    await flushPromises()

    expect(mockPublicProducts).toHaveBeenLastCalledWith(1, 12, '手机')
    expect(wrapper.find('.search-result').text()).toContain('手机')
  })

  it('搜索_清除搜索后恢复全部商品', async () => {
    mockPublicProducts.mockClear()
    const wrapper = mountHome()
    await flushPromises()

    await wrapper.find('.search-input').setValue('手机')
    await wrapper.find('.search').trigger('submit')
    await flushPromises()
    mockPublicProducts.mockResolvedValueOnce({ records: [], total: 0, page: 1, size: 12 })

    await wrapper.find('.search-clear').trigger('click')
    await flushPromises()

    expect(mockPublicProducts).toHaveBeenLastCalledWith(1, 12, '')
    expect((wrapper.find('.search-input').element as HTMLInputElement).value).toBe('')
  })
})
