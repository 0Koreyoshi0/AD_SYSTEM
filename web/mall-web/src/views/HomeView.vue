<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import { publicProducts, type ProductView } from '../api/mall'

const rows = ref<ProductView[]>([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    rows.value = (await publicProducts(1, 12)).records
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载商品失败')
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div v-loading="loading" class="home">
    <div class="home-inner">
      <section class="hero">
        <div class="hero-content">
          <span class="hero-badge">优选商城 · 品质电商</span>
          <h1>优选好物 · 品质生活</h1>
          <p>严选全球好物，正品保障，极速送达，让每一次购物都安心。</p>
        </div>
        <span class="hero-orb hero-orb-a" aria-hidden="true"></span>
        <span class="hero-orb hero-orb-b" aria-hidden="true"></span>
        <span class="hero-orb hero-orb-c" aria-hidden="true"></span>
      </section>

      <section class="products">
        <div class="section-head">
          <h2><span class="bar"></span>全部商品</h2>
          <span class="section-sub">精选上架好物</span>
        </div>
        <div v-if="rows.length" class="grid">
          <article v-for="item in rows" :key="item.id" class="card">
            <RouterLink :to="`/product/${item.id}`" class="cover-link">
              <img :src="item.coverUrl" alt="cover" class="cover" />
            </RouterLink>
            <div class="body">
              <RouterLink :to="`/product/${item.id}`" class="name">{{ item.name }}</RouterLink>
              <p class="price"><span class="cur">¥</span>{{ item.price }}</p>
              <p class="muted">类目 {{ item.categoryId }} · {{ item.keywords }}</p>
            </div>
          </article>
        </div>
        <el-empty v-if="!loading && rows.length === 0" description="暂无上架商品" />
      </section>
    </div>
  </div>
</template>

<style scoped>
.home {
  min-height: 60vh;
  background: var(--mall-bg);
}
.home-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px 20px 56px;
}
.hero {
  position: relative;
  display: flex;
  align-items: center;
  overflow: hidden;
  min-height: 200px;
  padding: 42px 48px;
  border-radius: 14px;
  background: linear-gradient(120deg, #b8140c 0%, #e1251b 46%, #ff6700 100%);
  color: #fff;
  box-shadow: 0 10px 26px rgba(225, 37, 27, .22);
  animation: mallRise .24s ease both;
}
.hero-content { position: relative; z-index: 1; }
.hero-badge {
  display: inline-block;
  margin-bottom: 14px;
  padding: 4px 12px;
  border: 1px solid rgba(255, 255, 255, .35);
  border-radius: 999px;
  background: rgba(255, 255, 255, .18);
  font-size: 12px;
  letter-spacing: 1px;
}
.hero h1 {
  margin: 0 0 10px;
  font-size: 32px;
  font-weight: 800;
  letter-spacing: 1px;
  line-height: 1.25;
}
.hero p {
  margin: 0;
  font-size: 14px;
  opacity: .92;
}
.hero-orb {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, .12);
  pointer-events: none;
}
.hero-orb-a { width: 280px; height: 280px; right: -60px; top: -120px; }
.hero-orb-b { width: 180px; height: 180px; right: 150px; bottom: -110px; background: rgba(255, 255, 255, .08); }
.hero-orb-c { width: 90px; height: 90px; right: 60px; bottom: 24px; background: rgba(255, 255, 255, .10); }
.products { margin-top: 28px; }
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}
.section-head h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  color: var(--mall-text);
  font-size: 20px;
  font-weight: 700;
}
.section-head .bar {
  width: 4px;
  height: 20px;
  border-radius: 2px;
  background: linear-gradient(180deg, var(--mall-red), var(--mall-orange));
}
.section-sub { color: var(--mall-text-2); font-size: 13px; }
.grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(220px, 1fr));
  gap: 20px;
}
.card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, .04);
  transition: transform .22s ease, box-shadow .22s ease;
  animation: mallRise .24s ease both;
}
.card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 28px rgba(0, 0, 0, .12);
}
.cover-link {
  display: block;
  overflow: hidden;
  aspect-ratio: 4 / 3;
  background: #f3f4f6;
}
.cover {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .25s ease;
}
.card:hover .cover { transform: scale(1.04); }
.body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
  padding: 14px 16px 16px;
}
.name {
  display: -webkit-box;
  min-height: 40px;
  overflow: hidden;
  color: var(--mall-text);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.45;
  text-decoration: none;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  transition: color .2s ease;
}
.name:hover { color: var(--mall-red); }
.price {
  display: flex;
  align-items: baseline;
  gap: 2px;
  margin: 0;
  color: var(--mall-red);
  font-size: 22px;
  font-weight: 700;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}
.price .cur { font-size: 13px; font-weight: 600; }
.muted {
  margin: 0;
  overflow: hidden;
  color: #9ca3af;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
@media (max-width: 1199px) {
  .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 767px) {
  .home-inner { padding: 16px 14px 40px; }
  .hero { min-height: 160px; padding: 28px 22px; }
  .hero h1 { font-size: 24px; }
  .hero p { font-size: 13px; }
  .grid { grid-template-columns: 1fr; gap: 16px; }
}
</style>
