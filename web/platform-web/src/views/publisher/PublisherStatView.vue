<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchPublisherStat, type PublisherStat } from '../../api/publisher'

const stat = ref<PublisherStat | null>(null)
const from = ref('')
const to = ref('')
const error = ref('')
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    stat.value = await fetchPublisherStat(from.value || undefined, to.value || undefined)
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
          <span>我的数据（按广告位 / 日期）</span>
          <div class="filters">
            <el-date-picker v-model="from" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
            <el-date-picker v-model="to" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
            <el-button @click="load">查询</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />

      <el-descriptions v-if="stat" :column="5" border size="small" class="summary">
        <el-descriptions-item label="曝光">{{ stat.impressions }}</el-descriptions-item>
        <el-descriptions-item label="点击">{{ stat.clicks }}</el-descriptions-item>
        <el-descriptions-item label="CTR（%）">{{ stat.ctr }}</el-descriptions-item>
        <el-descriptions-item label="请求数">{{ stat.requests }}</el-descriptions-item>
        <el-descriptions-item label="未填充率（%）">{{ stat.unfilledRate }}</el-descriptions-item>
      </el-descriptions>

      <el-table v-loading="loading" :data="stat?.rows ?? []" size="small">
        <el-table-column prop="slotCode" label="广告位" width="150" />
        <el-table-column prop="statDate" label="日期" width="120" />
        <el-table-column prop="impressions" label="曝光" width="100" />
        <el-table-column prop="clicks" label="点击" width="90" />
        <el-table-column prop="ctr" label="CTR（%）" width="100" />
        <el-table-column prop="requests" label="请求数" width="100" />
        <el-table-column prop="unfilled" label="未填充" width="100" />
        <el-table-column prop="unfilledRate" label="未填充率（%）" min-width="120" />
      </el-table>

      <p class="hint">未填充率 = 该位没有返回任何广告的请求占比，反映流量有没有卖出去。</p>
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
.hint {
  margin-top: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
