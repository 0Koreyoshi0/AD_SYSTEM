<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pageMembers, type MemberRow } from '../api/admin'

const rows = ref<MemberRow[]>([])
const loading = ref(false)
const page = ref(1)
const size = ref(10)
const total = ref(0)

async function load(): Promise<void> {
  loading.value = true
  try {
    const data = await pageMembers(page.value, size.value)
    rows.value = data.records
    total.value = data.total
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void load()
})

function onPageChange(next: number): void {
  page.value = next
  void load()
}

const statusText = (status: number): string => (status === 1 ? '正常' : '停用')
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">会员管理</h1>
        <p class="page-sub">各站点注册会员与绑定状态</p>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
      <div class="section-head">
        <h2 class="section-title">会员列表</h2>
      </div>
      <el-table v-loading="loading" :data="rows" empty-text="暂无会员">
        <el-table-column prop="memberCode" label="会员编号" width="150" />
        <el-table-column prop="memberName" label="名称" min-width="140" />
        <el-table-column prop="memberType" label="类型" width="110" />
        <el-table-column prop="siteCode" label="所属站点" width="110" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ statusText(row.status) }}</template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pager"
        layout="total, prev, pager, next"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </el-card>
  </div>
</template>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
@media (max-width: 767px) {
  .pager { justify-content: center; }
}
</style>
