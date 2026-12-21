import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

vi.mock('../../composables/useAuth', () => ({
  useAuth: () => ({ uid: { value: 'U100001' }, user: { value: { boundUid: '' } } })
}))

vi.mock('../../api/video', () => ({
  videoFeed: vi.fn(async () => ({
    records: [
      { id: 1, author: '数码老王', caption: '旗舰手机开箱', coverUrl: 'https://cdn/v1.png', videoUrl: 'https://cdn/v1.mp4', duration: 180, likeCnt: 1200, preroll: null },
      { id: 2, author: '数码老王', caption: '轻薄本拆机', coverUrl: 'https://cdn/v2.png', videoUrl: 'https://cdn/v2.mp4', duration: 240, likeCnt: 860, preroll: null },
      { id: 3, author: '家居研究所', caption: '卧室改造', coverUrl: 'https://cdn/v3.png', videoUrl: 'https://cdn/v3.mp4', duration: 260, likeCnt: 1800, preroll: null }
    ],
    total: 3,
    page: 1,
    size: 6
  })),
  slotAds: vi.fn(async (slotCode: string) => {
    if (slotCode === 'video_feed') {
      return {
        fallback: false,
        ads: [{ adId: 66, title: '信息流广告·旗舰手机', videoUrl: 'https://cdn/feed-ad.png', clickUrl: '/ad/click?ad=66', skipAfter: 5 }]
      }
    }
    return {
      fallback: false,
      ads: [{ adId: 21, title: '前贴片·家纺', videoUrl: 'https://cdn/pre.mp4', clickUrl: '/ad/click?ad=21', skipAfter: 5 }]
    }
  }),
  reportImpression: vi.fn(async () => undefined)
}))

import HomeView from '../HomeView.vue'

const stubs = {
  'el-card': { template: '<div class="el-card"><slot name="header" /><slot /></div>' },
  'el-empty': { props: ['description'], template: '<div class="el-empty">{{ description }}</div>' },
  'el-tag': { template: '<span class="el-tag"><slot /></span>' },
  'el-button': { template: '<button><slot /></button>' }
}

function mountHome() {
  return mount(HomeView, { global: { stubs, directives: { loading: () => {} } } })
}

describe('HomeView（短视频站）', () => {
  it('未选视频_提示点击右侧视频开始播放而不是没有广告', async () => {
    const wrapper = mountHome()
    await flushPromises()

    expect(wrapper.text()).toContain('点击右侧视频开始播放')
    expect(wrapper.text()).not.toContain('暂无贴片广告')
  })

  it('信息流广告位有广告_列表里出现广告卡片且只出现一次', async () => {
    const wrapper = mountHome()
    await flushPromises()

    expect(wrapper.text()).toContain('信息流广告·旗舰手机')
    expect(wrapper.findAll('.ad-cell')).toHaveLength(1)
    expect(wrapper.text()).toContain('广告')
  })
})
