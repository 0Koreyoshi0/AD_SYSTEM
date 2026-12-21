<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { newsDetail, type Article } from '../api/news'
import { useAdSlot } from '../composables/useAdSlot'
import { showPlaceholder } from '../composables/usePlaceholder'
import { useAuth } from '../composables/useAuth'
import { adClickHref } from '../composables/useAdClick'

const route = useRoute()
const article = ref<Article | null>(null)
const loading = ref(false)
const sidebar = useAdSlot('news_sidebar')
const { user } = useAuth()

/** 已绑定电商账号直接跳落地页；未绑定先跳电商登录页完成绑定。 */
function clickHref(landingUrl: string): string {
  return adClickHref(landingUrl, user.value?.boundUid ?? '')
}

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
  <div class="article-page">
    <el-row :gutter="20" class="article-row">
      <el-col :span="17" class="main-col">
        <el-card v-loading="loading" class="article-card">
          <template #header>{{ article?.title ?? '文章' }}</template>
          <p class="meta" v-if="article">{{ article.category }} · {{ article.publishedAt }}</p>
          <div class="content" v-if="article">{{ article.content ?? article.summary }}</div>
        </el-card>
      </el-col>
      <el-col :span="7" class="side-col">
        <el-card class="side-card">
          <template #header>推广</template>
          <div v-if="showPlaceholder(sidebar.fallback.value, sidebar.ads.value)" class="slot-fallback">广告位占位</div>
          <div
            v-for="ad in sidebar.ads.value"
            :key="ad.adId"
            :ref="(el) => watchVisibility(el as Element | null, ad.adId)"
            class="side-ad"
          >
            <a :href="clickHref(ad.clickUrl)"><img :src="ad.imgUrl" :alt="ad.title" /></a>
            <span class="ad-tag">广告</span>
            <p class="cap">{{ ad.title }}</p>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.article-page {
  box-sizing: border-box;
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px 20px 56px;
}
.article-row {
  align-items: flex-start;
}
.main-col,
.side-col {
  margin-bottom: 20px;
}
.article-card {
  overflow: hidden;
  border: 1px solid var(--news-border);
  border-radius: var(--news-radius);
  box-shadow: var(--news-shadow);
  animation: newsRise .24s ease both;
}
.article-card :deep(.el-card__header) {
  padding: 26px 32px 20px;
  border-bottom: 1px solid #f0f1f3;
  color: var(--news-text);
  font-size: 28px;
  font-weight: 800;
  line-height: 1.4;
  letter-spacing: .3px;
}
.article-card :deep(.el-card__body) {
  padding: 22px 32px 36px;
}
.meta {
  position: relative;
  margin: 0 0 22px;
  padding-left: 12px;
  color: var(--news-text-3);
  font-size: 13px;
  line-height: 1.5;
}
.meta::before {
  content: '';
  position: absolute;
  top: 50%;
  left: 0;
  width: 4px;
  height: 12px;
  border-radius: 2px;
  background: var(--news-red);
  transform: translateY(-50%);
}
.content {
  color: #374151;
  font-size: 16px;
  line-height: 1.95;
  letter-spacing: .2px;
  white-space: pre-wrap;
  word-break: break-word;
}
.side-card {
  position: sticky;
  top: 88px;
  overflow: hidden;
  border: 1px solid var(--news-border);
  border-radius: var(--news-radius);
  box-shadow: var(--news-shadow);
  animation: newsRise .26s ease both;
}
.side-card :deep(.el-card__header) {
  position: relative;
  padding: 16px 20px 16px 28px;
  border-bottom: 1px solid #f0f1f3;
  color: var(--news-text);
  font-size: 16px;
  font-weight: 700;
}
.side-card :deep(.el-card__header)::before {
  content: '';
  position: absolute;
  top: 50%;
  left: 16px;
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: var(--news-red);
  transform: translateY(-50%);
}
.side-card :deep(.el-card__body) {
  padding: 16px;
}
.side-ad {
  position: relative;
  margin-bottom: 14px;
  padding: 10px;
  border: 1px solid #f0f1f3;
  border-radius: 12px;
  background: #fafafa;
  transition: transform .2s ease, box-shadow .2s ease, border-color .2s ease;
}
.side-ad:last-child { margin-bottom: 0; }
.side-ad:hover {
  border-color: #f6d4d1;
  box-shadow: 0 8px 18px rgba(17, 24, 39, .08);
  transform: translateY(-2px);
}
.side-ad a {
  display: block;
  overflow: hidden;
  border-radius: 10px;
  background: #eef0f2;
}
.side-ad img {
  display: block;
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  border-radius: 10px;
  transition: transform .28s ease;
}
.side-ad:hover img { transform: scale(1.03); }
.ad-tag {
  position: absolute;
  top: 18px;
  right: 18px;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(17, 24, 39, .55);
  color: #fff;
  font-size: 10px;
  line-height: 1.4;
  letter-spacing: 1px;
  backdrop-filter: blur(4px);
}
.cap {
  display: -webkit-box;
  margin: 10px 4px 2px;
  overflow: hidden;
  color: var(--news-text);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.5;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.slot-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 140px;
  border: 1px dashed #d7dbe0;
  border-radius: 12px;
  background: #fafafa;
  color: var(--news-text-3);
  font-size: 13px;
}
@media (max-width: 900px) {
  .side-card { position: static; }
}
@media (max-width: 767px) {
  .article-page { padding: 16px 14px 40px; }
  .article-row { margin-left: 0 !important; margin-right: 0 !important; }
  .article-page :deep(.el-col-17),
  .article-page :deep(.el-col-7) {
    flex: 0 0 100%;
    max-width: 100%;
  }
  .article-page :deep(.el-col) { padding-left: 0 !important; padding-right: 0 !important; }
  .article-card :deep(.el-card__header) { padding: 20px 18px 16px; font-size: 22px; }
  .article-card :deep(.el-card__body) { padding: 18px 18px 28px; }
  .content { font-size: 15px; line-height: 1.85; }
  .side-card :deep(.el-card__body) { padding: 12px; }
  .main-col,
  .side-col { margin-bottom: 14px; }
}
</style>
