import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

const { mockNewsList } = vi.hoisted(() => ({
  mockNewsList: vi.fn(async () => ({
  records: [
    { id: 1, title: '头条一', summary: '摘要一', category: '数码', publishedAt: '2026-12-15 10:00' },
    { id: 2, title: '头条二', summary: '摘要二', category: '家居', publishedAt: '2026-12-15 09:00' }
  ],
  total: 2,
  page: 1,
  size: 10
  }))
}))

vi.mock('../../composables/useAuth', () => ({
  useAuth: () => ({ uid: { value: 'U100001' }, user: { value: { boundUid: '' } } })
}))

vi.mock('../../api/news', () => ({
  newsList: (...args: unknown[]) => mockNewsList(...(args as [])),
  slotAds: vi.fn(async (slotCode: string) => {
    if (slotCode === 'news_sidebar') {
      return {
        fallback: false,
        ads: [{
          adId: 66,
          title: '侧栏广告·家纺',
          imgUrl: 'https://cdn/side.png',
          clickUrl: '/ad/click?ad=66&target=http://127.0.0.1:5173/product/6'
        }]
      }
    }
    return {
      fallback: false,
      ads: [{
        adId: 11,
        title: '头条广告·旗舰手机',
        imgUrl: 'https://cdn/banner.png',
        clickUrl: '/ad/click?ad=11&target=http://127.0.0.1:5173/product/1'
      }]
    }
  }),
  reportImpression: vi.fn(async () => undefined)
}))

import HomeView from '../HomeView.vue'

const stubs = {
  'el-row': { template: '<div class="el-row"><slot /></div>' },
  'el-col': { template: '<div class="el-col"><slot /></div>' },
  'el-card': { template: '<div class="el-card"><slot name="header" /><slot /></div>' },
  'el-empty': { props: ['description'], template: '<div class="el-empty">{{ description }}</div>' },
  RouterLink: { props: ['to'], template: '<a><slot /></a>' }
}

function mountHome() {
  return mount(HomeView, { global: { stubs, directives: { loading: () => {} } } })
}

describe('HomeView（图文站）', () => {
  it('首页_两个广告位都有广告_头条与侧栏各一条且不同', async () => {
    const wrapper = mountHome()
    await flushPromises()

    // 头条是图片素材：标题在 alt 上，不在文本里
    expect(wrapper.findAll('.banner')).toHaveLength(1)
    expect(wrapper.find('.banner img').attributes('src')).toBe('https://cdn/banner.png')
    expect(wrapper.find('.banner img').attributes('alt')).toBe('头条广告·旗舰手机')

    expect(wrapper.findAll('.side-ad')).toHaveLength(1)
    expect(wrapper.text()).toContain('侧栏广告·家纺')
    expect(wrapper.text()).not.toContain('广告位占位')
    // 右栏不再展示「当前读者 / 全局 uid」这类后台信息
    expect(wrapper.text()).not.toContain('当前读者')
    expect(wrapper.text()).not.toContain('U100001')
  })

  it('频道条_只保留「推荐」一个频道', async () => {
    const wrapper = mountHome()
    await flushPromises()

    expect(wrapper.findAll('.channels .channel')).toHaveLength(1)
    expect(wrapper.find('.channels .channel').text()).toBe('推荐')
  })

  it('搜索_关键字按标题摘要查询_结果回填并显示关键词', async () => {
    mockNewsList.mockClear()
    const wrapper = mountHome()
    await flushPromises()

    await wrapper.find('.channel-search-input').setValue(' 手机 ')
    await wrapper.find('.channel-search').trigger('submit')
    await flushPromises()

    expect(mockNewsList).toHaveBeenLastCalledWith(1, 10, '手机')
    expect(wrapper.find('.search-result').text()).toContain('手机')
  })
})
