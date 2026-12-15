import { beforeEach, describe, expect, it, vi } from 'vitest'

const getSpy = vi.fn(async (_url: string, _params?: unknown) => ({ records: [], total: 0, page: 1, size: 6 }))

vi.mock('../request', () => ({
  request: {
    get: (url: string, params?: unknown) => getSpy(url, params),
    post: vi.fn()
  }
}))

import { videoFeed } from '../video'

describe('api/video（短视频站）', () => {
  beforeEach(() => {
    getSpy.mockClear()
  })

  it('videoFeed_登录后带uid_请求参数里带uid', async () => {
    await videoFeed(1, 6, 'U100001')

    expect(getSpy).toHaveBeenCalledWith('/api/video/feed', { page: 1, size: 6, uid: 'U100001' })
  })

  it('videoFeed_没有uid_请求参数不含uid', async () => {
    await videoFeed(1, 6)

    expect(getSpy).toHaveBeenCalledWith('/api/video/feed', { page: 1, size: 6 })
  })
})
