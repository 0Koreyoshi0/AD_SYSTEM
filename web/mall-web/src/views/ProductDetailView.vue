<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { publicProduct, reportBrowse, type ProductView } from '../api/mall'

const route = useRoute()
const product = ref<ProductView | null>(null)
const loading = ref(false)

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
  // 打开详情即上报浏览行为（后端异步转发平台，失败不影响页面）
  void reportBrowse(id, 45)
})
</script>

<template>
  <el-card v-loading="loading">
    <template #header>商品详情</template>
    <div v-if="product" class="detail">
      <img :src="product.coverUrl" alt="cover" class="cover" />
      <div class="meta">
        <h2>{{ product.name }}</h2>
        <p class="price">¥ {{ product.price }}</p>
        <p class="muted">类目 {{ product.categoryId }} · 关键词 {{ product.keywords }}</p>
        <p class="muted">打开本页已上报一次浏览行为，用于广告定向画像。</p>
      </div>
    </div>
    <el-empty v-else description="暂无商品" />
  </el-card>
</template>

<style scoped>
.detail {
  display: flex;
  gap: 24px;
}
.cover {
  width: 320px;
  border-radius: 8px;
}
.price {
  color: #f56c6c;
  font-size: 22px;
  font-weight: 600;
}
.muted {
  color: #909399;
  font-size: 13px;
}
</style>
