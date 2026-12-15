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
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">我的数据（按广告位 / 日期）</h1>
        <p class="page-sub">按日期范围查看各广告位流量与填充表现</p>
      </div>
      <div class="page-actions">
        <div class="filters">
          <el-date-picker v-model="from" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
          <el-date-picker v-model="to" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
          <el-button type="primary" @click="load">查询</el-button>
        </div>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon class="alert-block" />

    <div v-if="stat" class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-label">曝光</div>
        <div class="kpi-value">{{ stat.impressions }}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">点击</div>
        <div class="kpi-value">{{ stat.clicks }}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">CTR（%）</div>
        <div class="kpi-value">{{ stat.ctr }}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">请求数</div>
        <div class="kpi-value">{{ stat.requests }}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">未填充率（%）</div>
        <div class="kpi-value">{{ stat.unfilledRate }}</div>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
      <div class="section-head">
        <h2 class="section-title">广告位明细</h2>
      </div>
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
.alert-block { margin-bottom: 14px; }
.hint {
  margin: 14px 0 0;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f9fc;
  color: var(--pt-text-3);
  font-size: 12px;
  line-height: 1.6;
}
</style>
