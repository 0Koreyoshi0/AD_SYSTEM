<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  categories,
  createProduct,
  myProducts,
  updateProduct,
  type Category
} from '../api/mall'

const route = useRoute()
const router = useRouter()
const editingId = ref<number | null>(null)
const cats = ref<Category[]>([])
const saving = ref(false)
const form = reactive({
  name: '',
  categoryId: 1,
  keywords: '',
  price: 99,
  coverUrl: 'https://picsum.photos/seed/p/400/300',
  status: 1
})

onMounted(async () => {
  try {
    cats.value = await categories()
  } catch {
    cats.value = []
  }
  const id = route.params.id
  if (typeof id === 'string' && id !== 'new') {
    editingId.value = Number(id)
    const data = await myProducts()
    const found = data.records.find((item) => item.id === editingId.value)
    if (found) {
      Object.assign(form, {
        name: found.name,
        categoryId: found.categoryId,
        keywords: found.keywords,
        price: found.price,
        coverUrl: found.coverUrl,
        status: found.status
      })
    }
  }
})

async function save(): Promise<void> {
  if (!form.name.trim()) {
    ElMessage.warning('商品名必填')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateProduct(editingId.value, { ...form })
    } else {
      await createProduct({ ...form })
    }
    ElMessage.success('已保存')
    void router.push('/products')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-card>
    <template #header>{{ editingId ? '编辑商品' : '新增商品' }}</template>
    <el-form label-width="96px" style="max-width: 560px" @submit.prevent>
      <el-form-item label="商品名">
        <el-input v-model="form.name" placeholder="旗舰手机 Pro 12+256G" />
      </el-form-item>
      <el-form-item label="类目">
        <el-select v-model="form.categoryId" style="width: 100%">
          <el-option v-for="cat in cats" :key="cat.id" :label="`${cat.id} · ${cat.name}`" :value="cat.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键词">
        <el-input v-model="form.keywords" placeholder="手机,旗舰机,数码" />
      </el-form-item>
      <el-form-item label="价格">
        <el-input-number v-model="form.price" :min="0.01" :step="10" />
      </el-form-item>
      <el-form-item label="封面图">
        <el-input v-model="form.coverUrl" />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="上架" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        <el-button @click="router.push('/products')">返回</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>
