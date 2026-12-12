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
  <el-card>
    <template #header>
      <div class="head">
        <span>我的商品</span>
        <div>
          <RouterLink to="/product/new"><el-button type="primary" size="small">新增商品</el-button></RouterLink>
          <el-button size="small" @click="load">刷新</el-button>
        </div>
      </div>
    </template>
    <el-table v-loading="loading" :data="rows" empty-text="还没有商品">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="商品名" min-width="180" />
      <el-table-column prop="categoryId" label="类目" width="90" />
      <el-table-column prop="price" label="价格" width="110" />
      <el-table-column prop="keywords" label="关键词" min-width="150" />
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <RouterLink :to="`/product/${row.id}/edit`"><el-button size="small">编辑</el-button></RouterLink>
          <el-button size="small" type="danger" @click="remove(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<style scoped>
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
