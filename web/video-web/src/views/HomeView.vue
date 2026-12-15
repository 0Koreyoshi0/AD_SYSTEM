<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { videoFeed, type FeedItem } from '../api/video'
import { useAuth } from '../composables/useAuth'
import { useAdSlot, type PrerollAd } from '../composables/useAdSlot'
import { resolvePreroll } from '../composables/usePreroll'

const { uid } = useAuth()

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
      <template #header>{{ current ? current.caption : '点击右侧视频开始播放' }}</template>
      <div class="stage">
        <div v-if="activePreroll" class="preroll">
          <p class="ad-label">广告 · {{ activePreroll.title }}</p>
          <p class="hint">{{ skipLeft > 0 ? `贴片播放中，${skipLeft} 秒后可跳过` : '现在可以跳过' }}</p>
          <div class="actions">
            <el-button size="small" :disabled="skipLeft > 0" @click="skip">跳过广告</el-button>
            <a :href="activePreroll.clickUrl" class="click-through">了解详情</a>
          </div>
        </div>
        <el-empty v-else description="播放前将插播贴片广告" />
      </div>
    </el-card>

    <div class="list">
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
            <a :href="row.ad.clickUrl" class="click-through">了解详情</a>
          </div>
        </el-card>
      </template>
    </div>
  </div>
</template>

<style scoped>
.feed {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 16px;
}
.stage {
  min-height: 260px;
  background: #000;
  border-radius: 8px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
}
.preroll {
  text-align: center;
}
.ad-label {
  font-size: 16px;
  margin-bottom: 8px;
}
.hint {
  color: #c0c4cc;
  font-size: 13px;
}
.actions {
  margin-top: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
}
.click-through {
  color: #79bbff;
  font-size: 13px;
}
.list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.cell {
  cursor: pointer;
}
.cell :deep(.el-card__body) {
  display: flex;
  gap: 12px;
  padding: 8px;
}
.cover {
  width: 96px;
  height: 64px;
  object-fit: cover;
  border-radius: 6px;
}
.caption {
  color: #303133;
  font-size: 13px;
  margin: 0 0 6px;
}
.meta {
  color: #909399;
  font-size: 12px;
  margin: 0 0 6px;
}
</style>
