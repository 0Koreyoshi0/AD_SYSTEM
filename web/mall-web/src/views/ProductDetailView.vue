<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { publicProduct, reportBrowse, type ProductView } from '../api/mall'
import { useAuth } from '../composables/useAuth'

const route = useRoute()
const product = ref<ProductView | null>(null)
const loading = ref(false)
const { isLoggedIn } = useAuth()

onMounted(async () => {
  const id = Number(route.params.id)
  if (Number.isNaN(id)) {
    return
  }
  loading.value = true
  try {
    product.value = await publicProduct(id)
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '商品不存在')
  } finally {
    loading.value = false
  }
  // 登录后打开详情即上报浏览行为（未登录不报：没有 UID 就没有画像，也不能让 401 把人踢去登录）
  void reportBrowse(id, 45)
})
</script>

<template>
  <div class="page">
    <nav class="crumbs" aria-label="面包屑">
      <a href="/">首页</a>
      <span class="sep">/</span>
      <span class="current">商品详情</span>
    </nav>
    <el-card v-loading="loading" class="detail-card" shadow="never">
      <template #header>
        <div class="card-head">
          <span class="card-title">商品详情</span>
          <span class="card-tag">优选自营 · 品质保障</span>
        </div>
      </template>
      <div v-if="product" class="detail">
        <div class="gallery">
          <img :src="product.coverUrl" alt="cover" class="cover" />
        </div>
        <div class="meta">
          <h2>{{ product.name }}</h2>
          <div class="price-box">
            <span class="price-label">优选价</span>
            <p class="price"><span class="cur">¥</span>{{ product.price }}</p>
          </div>
          <p class="muted">
            <span class="chip">类目 {{ product.categoryId }}</span>
            <span class="dot">·</span>
            <span class="chip">关键词 {{ product.keywords }}</span>
          </p>
          <p class="info-note">
            <span class="info-icon" aria-hidden="true">i</span>
            <span v-if="isLoggedIn">打开本页已上报一次浏览行为，用于广告定向画像。</span>
            <span v-else>当前未登录，本次浏览不会计入偏好画像；登录后浏览才会影响推荐。</span>
          </p>
        </div>
      </div>
      <el-empty v-else description="暂无商品" />
    </el-card>
  </div>
</template>

<style scoped>
.page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px 20px 56px;
}
.crumbs {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
  color: var(--mall-text-2);
  font-size: 13px;
}
.crumbs a {
  color: var(--mall-text-2);
  text-decoration: none;
  transition: color .2s ease;
}
.crumbs a:hover { color: var(--mall-red); }
.crumbs .sep { color: #d1d5db; }
.crumbs .current { color: var(--mall-text); font-weight: 500; }
.detail-card { animation: mallRise .22s ease both; }
.detail-card :deep(.el-card__header) { padding: 14px 24px; }
.detail-card :deep(.el-card__body) { padding: 28px; }
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.card-title { font-size: 15px; font-weight: 600; color: var(--mall-text); }
.card-tag { color: var(--mall-text-2); font-size: 12px; font-weight: 400; }
.detail {
  display: flex;
  align-items: flex-start;
  gap: 36px;
}
.gallery {
  position: sticky;
  top: 88px;
  flex: 0 0 46%;
  max-width: 480px;
  overflow: hidden;
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  background: #f3f4f6;
}
.cover {
  display: block;
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: cover;
  transition: transform .25s ease;
}
.gallery:hover .cover { transform: scale(1.03); }
.meta {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.meta h2 {
  margin: 0;
  color: var(--mall-text);
  font-size: 24px;
  font-weight: 700;
  line-height: 1.4;
}
.price-box {
  display: flex;
  align-items: baseline;
  gap: 14px;
  padding: 18px 20px;
  border: 1px solid #ffe1de;
  border-radius: 10px;
  background: linear-gradient(90deg, #fff3f2, #fff9f5);
}
.price-label {
  color: var(--mall-red);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: .5px;
}
.price {
  display: flex;
  align-items: baseline;
  margin: 0;
  color: var(--mall-red);
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}
.price .cur { margin-right: 2px; font-size: 18px; font-weight: 600; }
.muted {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  color: var(--mall-text-2);
  font-size: 13px;
}
.chip {
  display: inline-flex;
  align-items: center;
  padding: 5px 12px;
  border-radius: 999px;
  background: #f3f4f6;
  color: #4b5563;
  font-size: 12px;
}
.dot { color: #d1d5db; }
.info-note {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  padding: 10px 14px;
  border: 1px solid #eceef2;
  border-radius: 10px;
  background: #f7f8fa;
  color: #6b7280;
  font-size: 12px;
  line-height: 1.6;
}
.info-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #e5e7eb;
  color: #6b7280;
  font-size: 11px;
  font-weight: 700;
  font-style: normal;
}
@media (max-width: 900px) {
  .detail { flex-direction: column; gap: 22px; }
  .gallery { position: static; flex: none; width: 100%; max-width: none; }
}
@media (max-width: 767px) {
  .page { padding: 14px 14px 40px; }
  .detail-card :deep(.el-card__body) { padding: 18px 16px; }
  .meta h2 { font-size: 20px; }
  .price-box { padding: 14px 16px; }
  .price { font-size: 28px; }
}
</style>
