<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adStat, myAds, type MallAdView } from '../api/mall'
import { statusText } from '../utils/adStatus'

interface Daily {
  statDate: string
  impressions: number
  clicks: number
  cost: number
}

interface AdStatView {
  summary?: { impressions: number; clicks: number; cost: number; ctr: string }
  daily?: Daily[]
}

const ads = ref<MallAdView[]>([])
const current = ref<number | null>(null)
const stat = ref<AdStatView | null>(null)
const loading = ref(false)

async function loadAds(): Promise<void> {
  try {
    ads.value = await myAds()
    if (ads.value.length > 0 && current.value === null) {
      current.value = ads.value[0].id
      await loadStat()
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载广告失败')
  }
}

async function loadStat(): Promise<void> {
  if (current.value === null) {
    return
  }
  loading.value = true
  try {
    stat.value = (await adStat(current.value)) as AdStatView
  } catch (e) {
    stat.value = null
    ElMessage.error(e instanceof Error ? e.message : '加载统计失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadAds()
})
</script>

<template>
  <el-card>
    <template #header>广告效果看板</template>
    <el-form inline @submit.prevent>
      <el-form-item label="选择广告">
        <el-select v-model="current" style="width: 280px" @change="loadStat">
          <el-option v-for="ad in ads" :key="ad.id" :label="`#${ad.id} ${ad.title}（${statusText(ad.status)}）`" :value="ad.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button :loading="loading" @click="loadStat">刷新</el-button>
      </el-form-item>
    </el-form>

    <el-row v-if="stat?.summary" :gutter="16" class="summary">
      <el-col :span="6"><el-statistic title="曝光" :value="stat.summary.impressions" /></el-col>
      <el-col :span="6"><el-statistic title="点击" :value="stat.summary.clicks" /></el-col>
      <el-col :span="6"><el-statistic title="消耗（元）" :value="Number(stat.summary.cost)" :precision="4" /></el-col>
      <el-col :span="6"><el-statistic title="点击率" :value="stat.summary.ctr" /></el-col>
    </el-row>

    <el-table v-loading="loading" :data="stat?.daily ?? []" empty-text="暂无按日数据" class="daily">
      <el-table-column prop="statDate" label="日期" width="140" />
      <el-table-column prop="impressions" label="曝光" width="120" />
      <el-table-column prop="clicks" label="点击" width="120" />
      <el-table-column prop="cost" label="消耗（元）" />
    </el-table>
  </el-card>
</template>

<style scoped>
.summary {
  margin: 16px 0;
}
.daily {
  margin-top: 8px;
}
</style>
