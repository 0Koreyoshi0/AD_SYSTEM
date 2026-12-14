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
  <div>
    <el-card>
      <template #header>
        <div class="bar">
          <span>我的数据（按站点）</span>
          <div class="filters">
            <el-date-picker v-model="from" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
            <el-date-picker v-model="to" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
            <el-button @click="load">查询</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />

      <el-descriptions v-if="stat" :column="4" border size="small" class="summary">
        <el-descriptions-item label="曝光">{{ stat.impressions }}</el-descriptions-item>
        <el-descriptions-item label="点击">{{ stat.clicks }}</el-descriptions-item>
        <el-descriptions-item label="CTR（%）">{{ stat.ctr }}</el-descriptions-item>
        <el-descriptions-item label="消耗">{{ stat.cost }}</el-descriptions-item>
      </el-descriptions>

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
