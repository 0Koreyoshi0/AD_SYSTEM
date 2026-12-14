<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { newsDetail, type Article } from '../api/news'
import { useAdSlot } from '../composables/useAdSlot'
import { showPlaceholder } from '../composables/usePlaceholder'

const route = useRoute()
const article = ref<Article | null>(null)
const loading = ref(false)
const sidebar = useAdSlot('news_sidebar')

function watchVisibility(el: Element | null, adId: number): void {
  if (!el || typeof IntersectionObserver === 'undefined') {
    return
  }
  const observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          void sidebar.onVisible(adId)
        }
      })
    },
    { threshold: 0.5 }
  )
  observer.observe(el)
}

onMounted(async () => {
  const id = Number(route.params.id)
  loading.value = true
  try {
    article.value = await newsDetail(id)
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '文章不存在')
  } finally {
    loading.value = false
  }
  await sidebar.load()
})
</script>

<template>
  <el-row :gutter="20">
    <el-col :span="17">
      <el-card v-loading="loading">
        <template #header>{{ article?.title ?? '文章' }}</template>
        <p class="meta" v-if="article">{{ article.category }} · {{ article.publishedAt }}</p>
        <div class="content" v-if="article">{{ article.content ?? article.summary }}</div>
      </el-card>
    </el-col>
    <el-col :span="7">
      <el-card>
        <template #header>推广</template>
        <div v-if="showPlaceholder(sidebar.fallback.value, sidebar.ads.value)" class="slot-fallback">广告位占位</div>
        <div
          v-for="ad in sidebar.ads.value"
          :key="ad.adId"
          :ref="(el) => watchVisibility(el as Element | null, ad.adId)"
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
.meta {
  color: #909399;
  font-size: 12px;
}
.content {
  line-height: 1.8;
  color: #303133;
  white-space: pre-wrap;
}
.side-ad img {
  width: 100%;
  border-radius: 6px;
}
.cap {
  font-size: 12px;
  color: #909399;
  margin: 6px 0 12px;
}
.slot-fallback {
  height: 120px;
  border: 1px dashed #dcdfe6;
  border-radius: 8px;
  color: #909399;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
