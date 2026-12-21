<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import { newsList, type Article } from '../api/news'
import { useAdSlot } from '../composables/useAdSlot'
import { showPlaceholder } from '../composables/usePlaceholder'
import { useAuth } from '../composables/useAuth'
import { adClickHref } from '../composables/useAdClick'

const articles = ref<Article[]>([])
const loading = ref(false)
const keyword = ref('')
const searched = ref('')
const banner = useAdSlot('news_banner')
/** 侧栏位：与头条同属图文站，互斥规则保证两条广告不同 */
const sidebar = useAdSlot('news_sidebar')
const { user } = useAuth()

/** 已绑定电商账号直接跳落地页；未绑定先跳电商登录页完成绑定。 */
function clickHref(landingUrl: string): string {
  return adClickHref(landingUrl, user.value?.boundUid ?? '')
}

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

async function load(q = ''): Promise<void> {
  loading.value = true
  try {
    articles.value = (await newsList(1, 10, q)).records
    searched.value = q
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载文章失败')
  } finally {
    loading.value = false
  }
}

function onSearch(): void {
  void load(keyword.value.trim())
}

function clearSearch(): void {
  keyword.value = ''
  if (searched.value !== '') {
    void load('')
  }
}

onMounted(async () => {
  await load()
  await banner.load()
  await sidebar.load()
})
</script>

<template>
  <div class="home-page">
    <div class="channel-bar">
      <span class="channel-today">
        <span class="live-dot" aria-hidden="true"></span>
        今日要闻
      </span>
      <nav class="channels">
        <span class="channel active">推荐</span>
      </nav>
      <form class="channel-search" @submit.prevent="onSearch">
        <input
          v-model="keyword"
          type="search"
          class="channel-search-input"
          placeholder="搜索新闻标题或摘要"
          aria-label="搜索新闻"
        />
        <button type="submit" class="channel-search-btn">搜索</button>
      </form>
      <span class="channel-sub">实时更新 · 为你精选</span>
    </div>

    <section v-if="articles.length" class="hero">
      <RouterLink :to="`/article/${articles[0].id}`" class="hero-main">
        <img v-if="articles[0].coverUrl" :src="articles[0].coverUrl" :alt="articles[0].title" class="hero-img" />
        <div class="hero-mask">
          <span class="hero-cat">{{ articles[0].category }}</span>
          <h2 class="hero-title">{{ articles[0].title }}</h2>
          <p class="hero-summary">{{ articles[0].summary }}</p>
          <span class="hero-time">{{ articles[0].publishedAt }}</span>
        </div>
      </RouterLink>
      <div v-if="articles.length > 1" class="hero-side">
        <RouterLink
          v-for="(item, i) in articles.slice(1, 5)"
          :key="item.id"
          :to="`/article/${item.id}`"
          class="brief"
        >
          <span class="brief-idx">{{ i + 1 }}</span>
          <span class="brief-main">
            <span class="brief-title">{{ item.title }}</span>
            <span class="brief-meta">{{ item.category }} · {{ item.publishedAt }}</span>
          </span>
        </RouterLink>
      </div>
    </section>

    <div v-if="showPlaceholder(banner.fallback.value, banner.ads.value)" class="slot-fallback">广告位占位（未登录或平台暂不可达）</div>
    <div
      v-for="ad in banner.ads.value"
      :key="ad.adId"
      :ref="(el) => watchVisibility(el as Element | null, ad.adId, banner.onVisible)"
      class="banner"
    >
      <a :href="clickHref(ad.clickUrl)"><img :src="ad.imgUrl" :alt="ad.title" /></a>
      <span class="ad-tag">广告</span>
    </div>

    <div class="content-row">
      <el-card v-loading="loading" class="list">
        <template #header>
          <div class="list-head">
            <span class="list-title">今日要闻</span>
            <span class="list-sub">最新资讯</span>
          </div>
        </template>
        <div v-for="item in articles" :key="item.id" class="article">
          <div class="article-body">
            <RouterLink :to="`/article/${item.id}`" class="title">{{ item.title }}</RouterLink>
            <p class="summary">{{ item.summary }}</p>
            <p class="meta">
              <span class="cat">{{ item.category }}</span>
              <span class="dot" aria-hidden="true"></span>
              <span class="time">{{ item.publishedAt }}</span>
            </p>
          </div>
          <RouterLink :to="`/article/${item.id}`" class="thumb-link" tabindex="-1">
            <img v-if="item.coverUrl" :src="item.coverUrl" :alt="item.title" class="thumb" loading="lazy" />
          </RouterLink>
        </div>
        <p v-if="searched" class="search-result">
          「{{ searched }}」的搜索结果：{{ articles.length }} 篇
          <button type="button" class="search-clear" @click="clearSearch">清除搜索</button>
        </p>
        <el-empty v-if="!loading && articles.length === 0" :description="searched ? '没有找到匹配的文章' : '暂无文章'" />
      </el-card>

      <aside class="side-col">
        <el-card class="side-card">
          <template #header>推广</template>
          <div v-if="showPlaceholder(sidebar.fallback.value, sidebar.ads.value)" class="slot-fallback side">广告位占位</div>
          <div
            v-for="ad in sidebar.ads.value"
            :key="ad.adId"
            :ref="(el) => watchVisibility(el as Element | null, ad.adId, sidebar.onVisible)"
            class="side-ad"
          >
            <a :href="clickHref(ad.clickUrl)"><img :src="ad.imgUrl" :alt="ad.title" /></a>
            <span class="ad-tag side-tag">广告</span>
            <p class="cap">{{ ad.title }}</p>
          </div>
        </el-card>

        <el-card class="hot-card">
          <template #header>热榜</template>
          <RouterLink
            v-for="(item, i) in articles.slice(0, 8)"
            :key="item.id"
            :to="`/article/${item.id}`"
            class="hot-item"
          >
            <span class="hot-rank" :class="'r' + (i + 1)">{{ i + 1 }}</span>
            <span class="hot-title">{{ item.title }}</span>
          </RouterLink>
        </el-card>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.home-page {
  box-sizing: border-box;
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px 20px 56px;
}

/* 频道条：左侧红点「今日要闻」，中间按真实分类生成频道，右侧更新提示 */
.channel-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 46px;
  margin-bottom: 16px;
  padding: 0 16px;
  background: #fff;
  border: 1px solid var(--news-border);
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, .03);
  animation: newsRise .22s ease both;
}
.channel-today {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  flex-shrink: 0;
  padding-right: 14px;
  border-right: 1px solid #f0f1f3;
  color: var(--news-red);
  font-size: 15px;
  font-weight: 800;
  letter-spacing: .5px;
}
.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--news-red);
  animation: livePulse 1.8s ease-in-out infinite;
}
.channels {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}
.channels::-webkit-scrollbar { display: none; }
.channel {
  flex-shrink: 0;
  padding: 5px 12px;
  border-radius: 999px;
  color: #4b5563;
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  transition: color .18s ease, background-color .18s ease;
}
.channel:hover,
.channel.active {
  color: var(--news-red);
  background: var(--news-red-soft);
}
.channel.active { font-weight: 700; }
.channel-sub {
  flex-shrink: 0;
  padding-left: 12px;
  border-left: 1px solid #f0f1f3;
  color: var(--news-text-3);
  font-size: 12px;
}
.channel-search {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 0 1 240px;
  min-width: 0;
}
.channel-search-input {
  flex: 1;
  min-width: 0;
  height: 30px;
  padding: 0 10px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f9fafb;
  color: var(--news-text);
  font-size: 13px;
  outline: none;
  transition: border-color .18s ease, background-color .18s ease;
}
.channel-search-input:focus {
  border-color: var(--news-red);
  background: #fff;
}
.channel-search-btn {
  flex-shrink: 0;
  height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: 8px;
  background: var(--news-red);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: filter .18s ease;
}
.channel-search-btn:hover { filter: brightness(1.06); }
.search-result {
  margin: 0 0 12px;
  color: var(--news-text-2);
  font-size: 13px;
}
.search-clear {
  margin-left: 8px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--news-red);
  font-size: 13px;
  cursor: pointer;
}

/* 头条区：左侧大图导读，右侧编号要闻 */
.hero {
  display: grid;
  grid-template-columns: minmax(0, 1.72fr) minmax(0, 1fr);
  background: #fff;
  border: 1px solid var(--news-border);
  border-radius: var(--news-radius);
  box-shadow: var(--news-shadow);
  overflow: hidden;
  animation: newsRise .26s ease both;
}
.hero-main {
  position: relative;
  display: block;
  min-height: 340px;
  overflow: hidden;
  background:
    radial-gradient(520px 260px at 12% 0%, rgba(225, 37, 27, .35), transparent 62%),
    linear-gradient(150deg, #2a1512 0%, #17181d 55%, #101216 100%);
  text-decoration: none;
}
.hero-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .5s ease;
}
.hero-main:hover .hero-img { transform: scale(1.03); }
.hero-mask {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 28px 30px;
  background: linear-gradient(180deg, rgba(12, 13, 17, 0) 30%, rgba(12, 13, 17, .55) 62%, rgba(12, 13, 17, .88) 100%);
}
.hero-cat {
  align-self: flex-start;
  margin-bottom: 10px;
  padding: 3px 10px;
  border-radius: 6px;
  background: var(--news-red);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: .5px;
}
.hero-title {
  display: -webkit-box;
  max-width: 92%;
  margin: 0;
  overflow: hidden;
  color: #fff;
  font-size: 26px;
  font-weight: 800;
  line-height: 1.42;
  letter-spacing: .3px;
  text-shadow: 0 2px 12px rgba(0, 0, 0, .4);
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.hero-summary {
  display: -webkit-box;
  max-width: 88%;
  margin: 10px 0 0;
  overflow: hidden;
  color: rgba(255, 255, 255, .78);
  font-size: 14px;
  line-height: 1.7;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.hero-time {
  margin-top: 12px;
  color: rgba(255, 255, 255, .55);
  font-size: 12px;
  letter-spacing: .3px;
}
.hero-side {
  display: flex;
  flex-direction: column;
  border-left: 1px solid #f0f1f3;
  background: #fff;
}
.brief {
  display: flex;
  flex: 1;
  gap: 12px;
  min-height: 0;
  padding: 16px 20px;
  border-bottom: 1px solid #f1f2f4;
  text-decoration: none;
  transition: background-color .18s ease;
}
.brief:last-child { border-bottom: 0; }
.brief:hover { background: #fbfbfc; }
.brief-idx {
  flex-shrink: 0;
  width: 20px;
  margin-top: 1px;
  color: #c4c9d0;
  font-family: Georgia, "Times New Roman", serif;
  font-size: 17px;
  font-style: italic;
  font-weight: 800;
  line-height: 1.2;
}
.brief:nth-child(1) .brief-idx { color: var(--news-red); }
.brief:nth-child(2) .brief-idx { color: var(--news-orange); }
.brief:nth-child(3) .brief-idx { color: #f5a623; }
.brief-main {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}
.brief-title {
  display: -webkit-box;
  overflow: hidden;
  color: var(--news-text);
  font-size: 15px;
  font-weight: 600;
  line-height: 1.5;
  transition: color .18s ease;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.brief:hover .brief-title { color: var(--news-red); }
.brief-meta {
  overflow: hidden;
  color: var(--news-text-3);
  font-size: 12px;
  white-space: nowrap;
  text-overflow: ellipsis;
}

/* 通栏广告位 */
.banner {
  position: relative;
  margin-top: 16px;
  border-radius: 12px;
  background: #fff;
  box-shadow: var(--news-shadow);
  overflow: hidden;
  animation: newsRise .24s ease both;
}
.banner a {
  display: block;
  overflow: hidden;
}
.banner img {
  display: block;
  width: 100%;
  height: 158px;
  object-fit: cover;
  transition: transform .5s ease;
}
.banner:hover img { transform: scale(1.02); }
.ad-tag {
  position: absolute;
  top: 12px;
  right: 12px;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(17, 24, 39, .55);
  color: #fff;
  font-size: 11px;
  line-height: 1.4;
  letter-spacing: 1px;
  backdrop-filter: blur(4px);
}
.slot-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 120px;
  margin-top: 16px;
  border: 1px dashed #d7dbe0;
  border-radius: 12px;
  background: #fff;
  color: var(--news-text-3);
  font-size: 13px;
}

/* 资讯流 + 侧栏 */
.content-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
  align-items: start;
  margin-top: 20px;
}
.list {
  overflow: hidden;
  border-radius: var(--news-radius);
  animation: newsRise .26s ease both;
}
.list :deep(.el-card__header) {
  position: relative;
  padding: 16px 20px 16px 30px;
}
.list :deep(.el-card__header)::before {
  content: '';
  position: absolute;
  top: 50%;
  left: 17px;
  width: 5px;
  height: 18px;
  border-radius: 3px;
  background: linear-gradient(180deg, var(--news-red), var(--news-orange));
  transform: translateY(-50%);
}
.list-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}
.list-title {
  color: var(--news-text);
  font-size: 20px;
  font-weight: 800;
  letter-spacing: .5px;
}
.list-sub {
  color: var(--news-text-3);
  font-size: 12px;
  font-weight: 400;
}
.list :deep(.el-card__body) { padding: 0; }
.article {
  display: flex;
  gap: 18px;
  padding: 18px 20px;
  border-bottom: 1px solid #f1f2f4;
  transition: background-color .18s ease;
}
.article:last-of-type { border-bottom: 0; }
.article:hover { background: #fbfbfc; }
.article-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}
.title {
  display: -webkit-box;
  overflow: hidden;
  color: var(--news-text);
  font-size: 18px;
  font-weight: 700;
  line-height: 1.5;
  letter-spacing: .2px;
  text-decoration: none;
  transition: color .18s ease;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.article:first-of-type .title { font-size: 20px; }
.article:hover .title { color: var(--news-red); }
.summary {
  display: -webkit-box;
  margin: 8px 0 0;
  overflow: hidden;
  color: #6b7280;
  font-size: 14px;
  line-height: 1.7;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: auto 0 0;
  padding-top: 10px;
  color: var(--news-text-3);
  font-size: 12px;
}
.cat {
  padding: 1px 7px;
  border-radius: 4px;
  background: var(--news-red-soft);
  color: var(--news-red);
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
}
.dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #d1d5db;
}
.thumb-link {
  flex-shrink: 0;
  width: 168px;
  height: 106px;
  overflow: hidden;
  border-radius: 10px;
  background: #eef0f2;
}
.thumb {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .32s ease;
}
.article:hover .thumb { transform: scale(1.04); }

.side-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.side-card,
.hot-card {
  overflow: hidden;
  animation: newsRise .28s ease both;
}
.side-card :deep(.el-card__header),
.hot-card :deep(.el-card__header) {
  position: relative;
  padding: 14px 18px 14px 26px;
  color: var(--news-text);
  font-size: 16px;
  font-weight: 700;
}
.side-card :deep(.el-card__header)::before,
.hot-card :deep(.el-card__header)::before {
  content: '';
  position: absolute;
  top: 50%;
  left: 15px;
  width: 4px;
  height: 15px;
  border-radius: 2px;
  background: var(--news-red);
  transform: translateY(-50%);
}
.side-card :deep(.el-card__body) { padding: 14px; }
.side-ad {
  position: relative;
  margin-bottom: 12px;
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
.side-tag {
  top: 18px;
  right: 18px;
  padding: 2px 8px;
  font-size: 10px;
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
.slot-fallback.side {
  height: 140px;
  margin-top: 0;
  margin-bottom: 0;
}
.hot-card :deep(.el-card__body) { padding: 8px 10px 12px; }
.hot-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 9px 8px;
  border-radius: 8px;
  text-decoration: none;
  transition: background-color .18s ease;
}
.hot-item:hover { background: #fafafa; }
.hot-rank {
  flex-shrink: 0;
  width: 18px;
  color: #b6bcc5;
  font-family: Georgia, "Times New Roman", serif;
  font-size: 15px;
  font-style: italic;
  font-weight: 800;
  line-height: 1.6;
  text-align: center;
}
.hot-rank.r1 { color: var(--news-red); }
.hot-rank.r2 { color: var(--news-orange); }
.hot-rank.r3 { color: #f5a623; }
.hot-title {
  display: -webkit-box;
  overflow: hidden;
  color: #374151;
  font-size: 13.5px;
  line-height: 1.6;
  transition: color .18s ease;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.hot-item:hover .hot-title { color: var(--news-red); }

@media (max-width: 1024px) {
  .content-row { grid-template-columns: minmax(0, 1fr) 300px; }
  .hero { grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr); }
  .hero-main { min-height: 300px; }
  .hero-title { font-size: 23px; }
  .thumb-link { width: 150px; height: 96px; }
}
@media (max-width: 860px) {
  .hero { grid-template-columns: 1fr; }
  .hero-side {
    border-left: 0;
    border-top: 1px solid #f0f1f3;
  }
  .content-row { grid-template-columns: 1fr; }
}
@media (max-width: 767px) {
  .home-page { padding: 12px 12px 40px; }
  .channel-bar {
    height: 42px;
    gap: 6px;
    margin-bottom: 12px;
    padding: 0 12px;
    border-radius: 10px;
  }
  .channel-today { padding-right: 10px; font-size: 14px; }
  .channel { padding: 4px 9px; font-size: 13px; }
  .channel-search { flex: 1 1 auto; }
  .channel-sub { display: none; }
  .hero { border-radius: 12px; }
  .hero-main { min-height: 250px; }
  .hero-mask { padding: 18px 16px; }
  .hero-title { max-width: 100%; font-size: 19px; }
  .hero-summary { max-width: 100%; font-size: 13px; }
  .brief { padding: 12px 14px; }
  .brief-title { font-size: 14px; }
  .banner { margin-top: 12px; border-radius: 10px; }
  .banner img { height: 120px; }
  .ad-tag { top: 8px; right: 8px; }
  .slot-fallback { margin-top: 12px; height: 96px; }
  .content-row { gap: 12px; margin-top: 12px; }
  .list :deep(.el-card__header) { padding: 13px 16px 13px 26px; }
  .list :deep(.el-card__header)::before { left: 14px; height: 16px; }
  .list-title { font-size: 18px; }
  .article { gap: 12px; padding: 14px; }
  .title { font-size: 16px; }
  .article:first-of-type .title { font-size: 17px; }
  .summary { margin-top: 6px; font-size: 13px; }
  .thumb-link { width: 112px; height: 74px; border-radius: 8px; }
  .side-col { gap: 12px; }
  .side-card :deep(.el-card__body) { padding: 12px; }
}

@keyframes livePulse {
  0%, 100% { box-shadow: 0 0 0 3px rgba(225, 37, 27, .16); }
  50% { box-shadow: 0 0 0 6px rgba(225, 37, 27, .05); }
}
@keyframes newsRise {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
