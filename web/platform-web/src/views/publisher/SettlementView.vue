<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchSettlement, type SettlementView } from '../../api/publisher'

const data = ref<SettlementView | null>(null)
const from = ref('')
const to = ref('')
const error = ref('')
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    data.value = await fetchSettlement(from.value || undefined, to.value || undefined)
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <el-card>
      <template #header>
        <div class="bar">
          <span>结算单</span>
          <div class="filters">
            <el-date-picker v-model="from" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
            <el-date-picker v-model="to" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
            <el-button @click="load">查询</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />

      <el-descriptions v-if="data" :column="1" border size="small" class="summary">
        <el-descriptions-item label="合计收入">{{ data.total }} 元</el-descriptions-item>
      </el-descriptions>

      <el-empty v-if="data && data.records.length === 0" description="这段时间还没有日结单（每日 00:05 生成）" />

      <el-table v-else v-loading="loading" :data="data?.records ?? []" size="small">
        <el-table-column prop="statDate" label="日期" width="140" />
        <el-table-column prop="impressions" label="曝光" width="120" />
        <el-table-column prop="clicks" label="点击" width="120" />
        <el-table-column prop="revenue" label="分成收入（元）" min-width="140" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.filters {
  display: flex;
  gap: 8px;
}
.summary {
  margin-bottom: 12px;
}
</style>
