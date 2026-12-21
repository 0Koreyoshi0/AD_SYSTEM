<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { videoFeed, type FeedItem } from '../api/video'
import { useAuth } from '../composables/useAuth'
import { useAdSlot, type PrerollAd } from '../composables/useAdSlot'
import { resolvePreroll } from '../composables/usePreroll'
import { adClickHref } from '../composables/useAdClick'

const { uid, user } = useAuth()

/** 已绑定电商账号直接跳落地页；未绑定先跳电商登录页完成绑定。 */
function clickHref(landingUrl: string): string {
  return adClickHref(landingUrl, user.value?.boundUid ?? '')
}

const items = ref<FeedItem[]>([])
const loading = ref(false)
const current = ref<FeedItem | null>(null)
/** 本次播放实际要播的贴片：feed 内嵌优先，否则用广告位接口那条 */
const activePreroll = ref<PrerollAd | null>(null)
const skipLeft = ref(0)
const slot = useAdSlot('video_preroll')
/** 信息流广告位：列表中间插一张广告卡片 */
const feedSlot = useAdSlot('video_feed')

/** 列表行：视频卡片 + 信息流广告卡片（广告位容量 1） */
type Row = { kind: 'video'; item: FeedItem } | { kind: 'ad'; ad: PrerollAd }

const rows = computed<Row[]>(() => {
  const feedAd = feedSlot.ads.value[0]
  const out: Row[] = []
  items.value.forEach((item, index) => {
    if (index === 2 && feedAd) {
      out.push({ kind: 'ad', ad: feedAd })
    }
    out.push({ kind: 'video', item })
  })
  if (feedAd && items.value.length < 3) {
    out.push({ kind: 'ad', ad: feedAd })
  }
  return out
})

let skipTimer: number | undefined

function beginSkipCountdown(seconds: number): void {
  skipLeft.value = seconds
  if (skipTimer !== undefined) {
    window.clearInterval(skipTimer)
  }
  skipTimer = window.setInterval(() => {
    skipLeft.value -= 1
    if (skipLeft.value <= 0) {
      window.clearInterval(skipTimer)
      skipTimer = undefined
    }
  }, 1000)
}

function play(item: FeedItem): void {
  current.value = item
  const preroll = resolvePreroll(item.preroll, slot.ads.value)
  activePreroll.value = preroll
  if (preroll) {
    beginSkipCountdown(preroll.skipAfter)
    void slot.onVisible(preroll.adId)
  }
}

function skip(): void {
  if (skipLeft.value > 0) {
    return
  }
  skipLeft.value = 0
  if (skipTimer !== undefined) {
    window.clearInterval(skipTimer)
    skipTimer = undefined
  }
}

/** 信息流广告可见即上报一次曝光 */
function reportFeedAd(): void {
  const ad = feedSlot.ads.value[0]
  if (ad) {
    void feedSlot.onVisible(ad.adId)
  }
}

async function loadFeed(): Promise<void> {
  loading.value = true
  try {
    // 带上 uid 后，后端会在每条视频里内嵌该用户的贴片
    items.value = (await videoFeed(1, 6, uid.value)).records
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载视频失败')
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await loadFeed()
  await slot.load()
  await feedSlot.load()
  reportFeedAd()
})

// 登录 / 切换账号后重新取数：feed 内嵌贴片与两个广告位都依赖 uid
watch(uid, async (next, prev) => {
  if (!next || next === prev) {
    return
  }
  await loadFeed()
  reportFeedAd()
})

onUnmounted(() => {
  if (skipTimer !== undefined) {
    window.clearInterval(skipTimer)
  }
})
</script>

<template>
  <div v-loading="loading" class="feed">
    <el-card class="player">
      <div class="stage">
        <div v-if="activePreroll" class="preroll">
          <span class="ad-badge">广告</span>
          <p class="ad-label">广告 · {{ activePreroll.title }}</p>
          <p class="hint">{{ skipLeft > 0 ? `贴片播放中，${skipLeft} 秒后可跳过` : '现在可以跳过' }}</p>
          <div class="actions">
            <el-button class="skip-btn" size="small" :disabled="skipLeft > 0" @click="skip">跳过广告</el-button>
            <a :href="clickHref(activePreroll.clickUrl)" class="click-through">了解详情</a>
          </div>
        </div>
        <el-empty v-else :description="current ? current.caption : '点击右侧视频开始播放'" />
      </div>
    </el-card>

    <div class="list">
      <div class="list-head">
        <span class="list-title">推荐视频</span>
        <span class="list-sub">为你精选</span>
      </div>
      <div class="list-body">
        <template v-for="row in rows" :key="row.kind === 'video' ? 'v' + row.item.id : 'ad' + row.ad.adId">
          <el-card v-if="row.kind === 'video'" shadow="hover" class="cell" @click="play(row.item)">
            <img :src="row.item.coverUrl" :alt="row.item.caption" class="cover" />
            <div class="body">
              <p class="caption">{{ row.item.caption }}</p>
              <p class="meta">{{ row.item.author }} · {{ row.item.duration }}s · {{ row.item.likeCnt }} 赞</p>
              <el-tag v-if="row.item.preroll" size="small" type="warning">含前贴片</el-tag>
            </div>
          </el-card>
          <el-card v-else shadow="hover" class="cell ad-cell">
            <img :src="row.ad.videoUrl" :alt="row.ad.title" class="cover" />
            <div class="body">
              <p class="caption"><el-tag size="small" type="danger">广告</el-tag> {{ row.ad.title }}</p>
              <p class="meta">信息流推荐</p>
              <a :href="clickHref(row.ad.clickUrl)" class="click-through">了解详情</a>
            </div>
          </el-card>
        </template>
      </div>
    </div>
  </div>
</template>

<style scoped>
.feed {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 20px;
  box-sizing: border-box;
  max-width: 1200px;
  height: calc(100vh - 65px);
  margin: 0 auto;
  padding: 20px;
  overflow: hidden;
}

/* 首页铺满视口：页面本身不滚动，滚动条只出现在推荐视频栏 */
:global(html:has(.feed)) { overflow: hidden; }

/* 左侧播放器：顶部让出标题行高度，与右侧第一张视频卡齐平，底部仍与列表对齐 */
.player {
  display: flex;
  flex-direction: column;
  min-height: 0;
  margin-top: 49px;
  overflow: hidden;
  animation: videoRise .24s ease both;
}
.player :deep(.el-card__body) {
  display: flex;
  flex: 1;
  min-height: 0;
  padding: 0;
}
.stage {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  width: 100%;
  min-height: 0;
  overflow: hidden;
  border-radius: 0;
  background:
    radial-gradient(620px 260px at 18% 0%, rgba(0, 184, 196, .20), transparent 62%),
    radial-gradient(520px 260px at 92% 100%, rgba(66, 99, 255, .22), transparent 64%),
    linear-gradient(160deg, #17181d 0%, #0d0e12 58%, #14161c 100%);
  color: #fff;
}
.stage::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(255, 255, 255, .055) 1px, transparent 1px);
  background-size: 18px 18px;
  pointer-events: none;
}
.stage :deep(.el-empty) {
  position: relative;
  z-index: 1;
  padding: 0;
}
.stage :deep(.el-empty__image) { opacity: .35; filter: grayscale(1) brightness(1.6); }
.stage :deep(.el-empty__description p) { color: rgba(255, 255, 255, .6); font-size: 13px; }

.preroll {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 460px;
  padding: 30px 34px;
  text-align: center;
  animation: videoRise .28s ease both;
}
.ad-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  margin-bottom: 12px;
  padding: 0 10px;
  border-radius: 6px;
  background: linear-gradient(135deg, #ff7a2e, #f25c05);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1px;
  box-shadow: 0 6px 16px -6px rgba(255, 106, 26, .55);
}
.ad-label {
  margin: 0 0 10px;
  color: #fff;
  font-size: 19px;
  font-weight: 600;
  line-height: 1.4;
  letter-spacing: .3px;
}
.hint {
  margin: 0;
  color: rgba(255, 255, 255, .62);
  font-size: 13px;
}
.actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  margin-top: 22px;
}
.skip-btn.el-button {
  height: 34px;
  padding: 0 18px;
  border-radius: 999px;
  border-color: rgba(255, 255, 255, .26);
  background: rgba(255, 255, 255, .1);
  color: #fff;
  font-size: 13px;
  backdrop-filter: blur(6px);
  transition: background-color .18s ease, border-color .18s ease, color .18s ease;
}
.skip-btn.el-button:not(.is-disabled):hover {
  border-color: var(--video-accent);
  background: rgba(0, 184, 196, .22);
  color: #fff;
}
.skip-btn.el-button.is-disabled {
  border-color: rgba(255, 255, 255, .14);
  background: rgba(255, 255, 255, .06);
  color: rgba(255, 255, 255, .45);
}
.click-through {
  color: #5fd6de;
  font-size: 13px;
  font-weight: 500;
  text-decoration: none;
  transition: color .18s ease;
}
.click-through:hover { color: #fff; }

/* 右侧视频 / 广告卡片流：整列定高，栏内滚动 */
.list {
  display: flex;
  flex-direction: column;
  /* 减去播放器卡片的 1px 边框，列表底边与视频框底边落在同一条线上 */
  height: calc(100% - 1px);
  min-width: 0;
  min-height: 0;
}
/* 标题行固定 49px，左侧播放器顶部让出同等高度后与首卡齐平 */
.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-shrink: 0;
  box-sizing: border-box;
  height: 49px;
  padding: 0 2px;
}
.list-title {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--video-text);
  font-size: 16px;
  font-weight: 700;
}
.list-title::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: linear-gradient(180deg, var(--video-ink), var(--video-accent));
}
.list-sub {
  color: var(--video-text-3);
  font-size: 12px;
}
.list-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  padding-top: 1px;
  padding-right: 10px;
  overflow-y: auto;
}
.list-body::-webkit-scrollbar { width: 8px; }
.list-body::-webkit-scrollbar-button { display: none; }
.list-body::-webkit-scrollbar-track { background: transparent; }
.list-body::-webkit-scrollbar-thumb {
  border: 2px solid transparent;
  border-radius: 999px;
  background: #c9cfd6;
  background-clip: content-box;
}
.list-body::-webkit-scrollbar-thumb:hover { background-color: #a9b1bb; }
.cell {
  flex-shrink: 0;
  overflow: hidden;
  cursor: pointer;
  animation: videoRise .22s ease both;
  transition: transform .2s ease, box-shadow .2s ease, border-color .2s ease;
}
.cell:hover {
  transform: translateY(-2px);
  border-color: #c6e7ea;
  box-shadow: var(--video-shadow-hover);
}
.cell :deep(.el-card__body) {
  display: flex;
  gap: 12px;
  padding: 10px;
}
.cover {
  flex-shrink: 0;
  width: 124px;
  height: 78px;
  object-fit: cover;
  border-radius: 8px;
  background: #e9ebef;
  transition: transform .25s ease;
}
.cell:hover .cover { transform: scale(1.03); }
.body {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  gap: 6px;
  min-width: 0;
  flex: 1;
}
.caption {
  display: -webkit-box;
  margin: 0;
  overflow: hidden;
  color: var(--video-text);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.45;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  transition: color .18s ease;
}
.cell:hover .caption { color: var(--video-accent-dark); }
.meta {
  margin: 0;
  overflow: hidden;
  color: var(--video-text-3);
  font-size: 12px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 100%;
}
.cell .click-through {
  color: var(--video-accent-dark);
  font-size: 12px;
}
.cell .click-through:hover { color: var(--video-ink); }

/* 信息流广告卡片：橙色描边 + 暖白底，与普通视频卡明显区分 */
.ad-cell {
  position: relative;
  border-color: rgba(255, 106, 26, .45);
  background: linear-gradient(135deg, #fff 0%, #fff6ef 100%);
}
.ad-cell::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  width: 3px;
  height: 100%;
  background: linear-gradient(180deg, #ff7a2e, #ffb347);
}
.ad-cell:hover {
  border-color: #ff7a2e;
  box-shadow: 0 12px 26px -12px rgba(255, 106, 26, .35);
}
.ad-cell .caption { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.ad-cell :deep(.el-tag) {
  flex-shrink: 0;
  height: 20px;
  padding: 0 7px;
  font-size: 11px;
  line-height: 20px;
  letter-spacing: .5px;
}
.ad-cell .meta { color: #d95f00; }

@media (max-width: 960px) {
  .feed {
    grid-template-columns: 1fr;
    height: auto;
    padding: 20px 20px 40px;
    overflow: visible;
  }
  :global(html:has(.feed)) { overflow: auto; }
  .player { display: block; height: auto; margin-top: 0; }
  .player :deep(.el-card__body) { display: block; }
  .stage { flex: none; min-height: 300px; }
  .list { height: auto; }
  .list-body { overflow: visible; padding-right: 0; }
}
@media (max-width: 767px) {
  .feed { padding: 14px 12px 40px; gap: 14px; }
  .stage { min-height: 210px; }
  .preroll { padding: 20px 16px; }
  .ad-label { font-size: 16px; }
  .cover { width: 108px; height: 70px; }
  .caption { font-size: 13px; }
}
</style>
