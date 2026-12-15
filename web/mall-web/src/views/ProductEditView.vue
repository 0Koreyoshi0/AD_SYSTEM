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
  <div class="mall-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ editingId ? '编辑商品' : '新增商品' }}</h1>
        <p class="page-sub">完善商品信息，保存后即时同步至商城展示</p>
      </div>
      <span class="head-badge">商品管理</span>
    </div>
    <div class="edit-layout">
      <el-card class="form-card" shadow="never">
        <el-form label-width="96px" @submit.prevent>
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
      <aside class="side-card">
        <h3>填写说明</h3>
        <ul class="tips">
          <li><span class="tip-dot"></span>商品名称为必填项，建议突出品牌与规格。</li>
          <li><span class="tip-dot"></span>关键词用英文逗号分隔，便于广告定向匹配。</li>
          <li><span class="tip-dot"></span>封面图建议使用 4:3 比例的高清图片。</li>
          <li><span class="tip-dot"></span>状态关闭后商品将从商城首页下架。</li>
        </ul>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.form-card :deep(.el-form) { max-width: 640px; }
.form-card :deep(.el-input-number) { width: 100%; max-width: 240px; }
.tips {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.tips li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: var(--mall-text-2);
  font-size: 12px;
  line-height: 1.7;
}
.tip-dot {
  flex-shrink: 0;
  width: 6px;
  height: 6px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--mall-red);
}
</style>
