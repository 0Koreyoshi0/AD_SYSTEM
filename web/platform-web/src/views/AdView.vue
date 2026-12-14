<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { offlineAd, pageAds, type AdRow } from '../api/admin'
import { statusText } from '../utils/adStatus'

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
  <el-card>
    <template #header>
      <div class="head">
        <span>广告列表</span>
        <div class="filters">
          <el-select v-model="status" placeholder="全部状态" clearable style="width: 150px" @change="load">
            <el-option label="待审 AUDITING" value="AUDITING" />
            <el-option label="投放中 ONLINE" value="ONLINE" />
            <el-option label="已驳回 REJECTED" value="REJECTED" />
            <el-option label="已下线 OFFLINE" value="OFFLINE" />
            <el-option label="预算耗尽 EXHAUSTED" value="EXHAUSTED" />
          </el-select>
          <el-button size="small" @click="load">刷新</el-button>
        </div>
      </div>
    </template>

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
</template>

<style scoped>
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.filters {
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
