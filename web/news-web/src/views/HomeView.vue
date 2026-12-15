<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import { newsList, type Article } from '../api/news'
import { useAdSlot } from '../composables/useAdSlot'
import { showPlaceholder } from '../composables/usePlaceholder'
import { useAuth } from '../composables/useAuth'

const { uid } = useAuth()
const articles = ref<Article[]>([])
const loading = ref(false)
const banner = useAdSlot('news_banner')
/** 侧栏位：与头条同属图文站，互斥规则保证两条广告不同 */
const sidebar = useAdSlot('news_sidebar')

const observers: IntersectionObserver[] = []

function watchVisibility(el: Element | null, adId: number, report: (id: number) => Promise<void>): void {
  if (!el || typeof IntersectionObserver === 'undefined') {
    return
  }
  const observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          void report(adId)
        }
      })
    },
    { threshold: 0.5 }
  )
  observer.observe(el)
  observers.push(observer)
}

onMounted(async () => {
  loading.value = true
  try {
    articles.value = (await newsList(1, 10)).records
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载文章失败')
  } finally {
    loading.value = false
  }
  await banner.load()
  await sidebar.load()
})
</script>

<template>
  <el-row :gutter="20">
    <el-col :span="17">
      <div v-if="showPlaceholder(banner.fallback.value, banner.ads.value)" class="slot-fallback">广告位占位（未登录或平台暂不可达）</div>
      <div
        v-for="ad in banner.ads.value"
        :key="ad.adId"
        :ref="(el) => watchVisibility(el as Element | null, ad.adId, banner.onVisible)"
        class="banner"
      >
        <a :href="ad.clickUrl"><img :src="ad.imgUrl" :alt="ad.title" /></a>
        <span class="ad-tag">广告</span>
      </div>

      <el-card v-loading="loading" class="list">
        <template #header>今日要闻</template>
        <div v-for="item in articles" :key="item.id" class="article">
          <RouterLink :to="`/article/${item.id}`" class="title">{{ item.title }}</RouterLink>
          <p class="summary">{{ item.summary }}</p>
          <p class="meta">{{ item.category }} · {{ item.publishedAt }}</p>
        </div>
        <el-empty v-if="!loading && articles.length === 0" description="暂无文章" />
      </el-card>
    </el-col>
    <el-col :span="7">
      <el-card>
        <template #header>当前读者</template>
        <p v-if="uid">{{ uid }}</p>
        <p v-else class="muted">未登录：广告位不请求平台，显示占位</p>
      </el-card>

      <el-card class="side-card">
        <template #header>推广</template>
        <div v-if="showPlaceholder(sidebar.fallback.value, sidebar.ads.value)" class="slot-fallback side">广告位占位</div>
        <div
          v-for="ad in sidebar.ads.value"
          :key="ad.adId"
          :ref="(el) => watchVisibility(el as Element | null, ad.adId, sidebar.onVisible)"
          class="side-ad"
        >
          <a :href="ad.clickUrl"><img :src="ad.imgUrl" :alt="ad.title" /></a>
          <p class="cap">{{ ad.title }}</p>
        </div>
      </el-card>
    </el-col>
  </el-row>
</template>

<style scoped>
.banner {
  position: relative;
  margin-bottom: 16px;
}
.banner img {
  width: 100%;
  border-radius: 8px;
  display: block;
}
.ad-tag {
  position: absolute;
  right: 8px;
  bottom: 8px;
  background: rgba(0, 0, 0, 0.5);
  color: #fff;
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 4px;
}
.slot-fallback {
  height: 90px;
  border: 1px dashed #dcdfe6;
  border-radius: 8px;
  color: #909399;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 16px;
}
.article {
  padding: 12px 0;
  border-bottom: 1px solid #f0f2f5;
}
.title {
  color: #303133;
  font-weight: 600;
  text-decoration: none;
}
.summary {
  color: #606266;
  font-size: 13px;
  margin: 6px 0;
}
.meta {
  color: #909399;
  font-size: 12px;
  margin: 0;
}
.muted {
  color: #909399;
  font-size: 13px;
}
.side-card {
  margin-top: 16px;
}
.side-ad img {
  width: 100%;
  border-radius: 6px;
  display: block;
}
.cap {
  font-size: 12px;
  color: #909399;
  margin: 6px 0 12px;
}
.slot-fallback.side {
  height: 120px;
  margin-bottom: 0;
}
</style>
