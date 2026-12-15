<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchAdvertiserStat, type AdvertiserStat } from '../../api/advertiser'

const stat = ref<AdvertiserStat | null>(null)
const from = ref('')
const to = ref('')
const error = ref('')
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    stat.value = await fetchAdvertiserStat(from.value || undefined, to.value || undefined)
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
        <h1 class="page-title">我的数据（按站点）</h1>
        <p class="page-sub">按日期范围查看各站点曝光、点击与消耗表现</p>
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
        <div class="kpi-label">消耗</div>
        <div class="kpi-value">{{ stat.cost }}</div>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
      <div class="section-head">
        <h2 class="section-title">分站点明细</h2>
      </div>
      <el-table v-loading="loading" :data="stat?.sites ?? []" size="small">
        <el-table-column prop="siteCode" label="站点" width="110" />
        <el-table-column prop="impressions" label="曝光" width="110" />
        <el-table-column prop="clicks" label="点击" width="100" />
        <el-table-column prop="ctr" label="CTR（%）" width="110" />
        <el-table-column prop="cost" label="消耗" width="110" />
        <el-table-column prop="invited" label="被邀请参投" width="120" />
        <el-table-column prop="decided" label="应答投" width="110" />
        <el-table-column prop="unfilled" label="未填充请求" min-width="110" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.alert-block { margin-bottom: 14px; }
</style>
