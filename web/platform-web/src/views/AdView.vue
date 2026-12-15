<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { offlineAd, pageAds, type AdRow } from '../api/admin'
import { AD_STATUS_TEXT, statusText } from '../utils/adStatus'

const rows = ref<AdRow[]>([])
const loading = ref(false)
const status = ref('')
const page = ref(1)
const size = ref(10)
const total = ref(0)

async function load(): Promise<void> {
  loading.value = true
  try {
    const data = await pageAds(status.value || undefined, page.value, size.value)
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

async function takeOffline(row: AdRow): Promise<void> {
  try {
    await offlineAd(row.id)
    ElMessage.success('已下线')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '下线失败')
  }
}

function onPageChange(next: number): void {
  page.value = next
  void load()
}
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">广告列表</h1>
        <p class="page-sub">按状态筛选，可强制下线</p>
      </div>
      <div class="page-actions">
        <div class="filters">
          <el-select v-model="status" placeholder="全部状态" style="width: 150px" @change="load">
            <el-option label="全部状态" value="" />
            <el-option v-for="(label, key) in AD_STATUS_TEXT" :key="key" :label="label" :value="key" />
          </el-select>
          <el-button @click="load">刷新</el-button>
        </div>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" empty-text="暂无广告">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="160" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">{{ statusText(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="bidPrice" label="出价" width="90" />
        <el-table-column prop="budgetRemaining" label="余额" width="100" />
        <el-table-column prop="rejectReason" label="驳回理由" min-width="140" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'ONLINE'"
              type="warning"
              size="small"
              @click="takeOffline(row)"
            >下线</el-button>
          </template>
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
