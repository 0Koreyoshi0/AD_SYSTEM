<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteInterestTag,
  fetchInterest,
  saveInterestTag,
  type InterestTag
} from '../api/admin'

const uid = ref('U100001')
const tags = ref<InterestTag[]>([])
const loading = ref(false)
const editing = ref<InterestTag>({ tagType: 'KEYWORD', tagValue: '', weight: 10 })

async function search(): Promise<void> {
  if (!uid.value.trim()) {
    ElMessage.warning('请输入全局 UID')
    return
  }
  loading.value = true
  try {
    const view = await fetchInterest(uid.value.trim())
    tags.value = view.tags
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '查询失败')
  } finally {
    loading.value = false
  }
}

async function save(): Promise<void> {
  if (!editing.value.tagValue.trim()) {
    ElMessage.warning('标签值不能为空')
    return
  }
  try {
    const view = await saveInterestTag(uid.value.trim(), editing.value.tagType, editing.value.tagValue.trim(), editing.value.weight)
    tags.value = view.tags
    ElMessage.success('已保存')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  }
}

async function remove(tag: InterestTag): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除标签「${tag.tagValue}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const view = await deleteInterestTag(uid.value.trim(), tag.tagType, tag.tagValue)
    tags.value = view.tags
    ElMessage.success('已删除')
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">兴趣档案</h1>
        <p class="page-sub">按全局 UID 查询标签权重，支持人工增删改</p>
      </div>
    </div>

    <el-card class="panel-card" shadow="never">
      <el-form inline class="query-form" @submit.prevent>
        <el-form-item label="全局 UID">
          <el-input v-model="uid" placeholder="U100001" style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="search">查询</el-button>
        </el-form-item>
      </el-form>

      <el-divider content-position="left">人工维护</el-divider>
      <el-form inline class="edit-form" @submit.prevent>
        <el-form-item label="类型">
          <el-select v-model="editing.tagType" style="width: 130px">
            <el-option label="类目 CATEGORY" value="CATEGORY" />
            <el-option label="关键词 KEYWORD" value="KEYWORD" />
          </el-select>
        </el-form-item>
        <el-form-item label="标签值">
          <el-input v-model="editing.tagValue" placeholder="类目 ID 或关键词" style="width: 180px" />
        </el-form-item>
        <el-form-item label="权重">
          <el-input-number v-model="editing.weight" :min="0" :max="100" :step="1" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" plain @click="save">保存标签</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="tags" empty-text="暂无标签" class="tag-table">
        <el-table-column prop="tagType" label="类型" width="130" />
        <el-table-column prop="tagValue" label="标签值" min-width="180" />
        <el-table-column prop="weight" label="权重" width="110" />
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.query-form,
.edit-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}
.query-form :deep(.el-form-item),
.edit-form :deep(.el-form-item) {
  max-width: 100%;
  margin-bottom: 12px;
  margin-right: 14px;
}
.query-form :deep(.el-form-item__content),
.edit-form :deep(.el-form-item__content) {
  min-width: 0;
  max-width: 100%;
}
.query-form :deep(.el-input),
.edit-form :deep(.el-input),
.edit-form :deep(.el-select) { max-width: 100%; }
:deep(.el-divider) { margin: 8px 0 18px; }
.edit-form { margin-bottom: 4px; }
.tag-table { margin-top: 4px; }
@media (max-width: 767px) {
  .query-form :deep(.el-form-item),
  .edit-form :deep(.el-form-item) {
    margin-right: 0;
    width: 100%;
  }
  .query-form :deep(.el-form-item__content),
  .edit-form :deep(.el-form-item__content) { flex: 1; }
  .query-form :deep(.el-input),
  .edit-form :deep(.el-input),
  .edit-form :deep(.el-select) { width: 100% !important; }
}
</style>
