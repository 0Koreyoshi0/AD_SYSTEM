<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { videoFeed, type FeedItem } from '../api/video'
import { useAdSlot, type PrerollAd } from '../composables/useAdSlot'
import { resolvePreroll } from '../composables/usePreroll'

const items = ref<FeedItem[]>([])
const loading = ref(false)
const current = ref<FeedItem | null>(null)
/** 本次播放实际要播的贴片：feed 内嵌优先，否则用广告位接口那条 */
const activePreroll = ref<PrerollAd | null>(null)
const skipLeft = ref(0)
const slot = useAdSlot('video_preroll')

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

onMounted(async () => {
  loading.value = true
  try {
    items.value = (await videoFeed(1, 6)).records
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载视频失败')
  } finally {
    loading.value = false
  }
  await slot.load()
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
        <el-empty v-else description="暂无贴片广告（未登录或平台不可达时不插广告）" />
      </div>
    </el-card>

    <div class="list">
      <el-card v-for="item in items" :key="item.id" shadow="hover" class="cell" @click="play(item)">
        <img :src="item.coverUrl" :alt="item.caption" class="cover" />
        <div class="body">
          <p class="caption">{{ item.caption }}</p>
          <p class="meta">{{ item.author }} · {{ item.duration }}s · {{ item.likeCnt }} 赞</p>
          <el-tag v-if="item.preroll" size="small" type="warning">含前贴片</el-tag>
        </div>
      </el-card>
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
