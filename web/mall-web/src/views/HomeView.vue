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
  <div v-loading="loading">
    <el-row :gutter="16">
      <el-col v-for="item in rows" :key="item.id" :span="6" class="cell">
        <el-card shadow="hover" :body-style="{ padding: '0' }">
          <img :src="item.coverUrl" alt="cover" class="cover" />
          <div class="body">
            <RouterLink :to="`/product/${item.id}`" class="name">{{ item.name }}</RouterLink>
            <p class="price">¥ {{ item.price }}</p>
            <p class="muted">类目 {{ item.categoryId }} · {{ item.keywords }}</p>
          </div>
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && rows.length === 0" description="暂无上架商品" />
  </div>
</template>

<style scoped>
.cell {
  margin-bottom: 16px;
}
.cover {
  width: 100%;
  height: 160px;
  object-fit: cover;
  display: block;
}
.body {
  padding: 12px;
}
.name {
  color: #303133;
  font-weight: 600;
  text-decoration: none;
}
.price {
  color: #f56c6c;
  font-size: 18px;
  margin: 6px 0;
}
.muted {
  color: #909399;
  font-size: 12px;
  margin: 0;
}
</style>
