<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import { myProducts, deleteProduct, type ProductView } from '../api/mall'

const rows = ref<ProductView[]>([])
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    rows.value = (await myProducts()).records
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function remove(id: number): Promise<void> {
  try {
    await deleteProduct(id)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="mall-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">我的商品</h1>
        <p class="page-sub">管理店铺商品，随时维护价格、关键词与上架状态</p>
      </div>
      <div class="page-actions">
        <RouterLink to="/product/new"><el-button type="primary">新增商品</el-button></RouterLink>
        <el-button @click="load">刷新</el-button>
      </div>
    </div>
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" empty-text="还没有商品">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="商品名" min-width="180" />
        <el-table-column prop="categoryId" label="类目" width="90" />
        <el-table-column prop="price" label="价格" width="110" class-name="price-col" />
        <el-table-column prop="keywords" label="关键词" min-width="150" />
        <el-table-column label="操作" width="200">
          <template #default="{ row }">
            <RouterLink :to="`/product/${row.id}/edit`"><el-button link type="primary" size="small">编辑</el-button></RouterLink>
            <el-button link type="danger" size="small" @click="remove(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.table-card :deep(.price-col) {
  color: var(--mall-red);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.table-card :deep(.el-button.is-link) { padding: 4px 6px; }
.table-card :deep(.el-table__row:last-child td) { border-bottom: none; }
</style>
