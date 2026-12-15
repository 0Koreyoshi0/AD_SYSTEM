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
  <div class="mall-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">广告效果看板</h1>
        <p class="page-sub">实时掌握广告曝光、点击与消耗表现</p>
      </div>
      <span class="head-badge">数据看板</span>
    </div>

    <el-card class="filter-card" shadow="never">
      <el-form inline class="filter-form" @submit.prevent>
        <el-form-item label="选择广告">
          <el-select v-model="current" style="width: 280px" @change="loadStat">
            <el-option v-for="ad in ads" :key="ad.id" :label="`#${ad.id} ${ad.title}（${statusText(ad.status)}）`" :value="ad.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button :loading="loading" @click="loadStat">刷新</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <div v-if="stat?.summary" class="stat-grid">
      <div class="stat-card stat-1">
        <el-statistic title="曝光" :value="stat.summary.impressions" />
      </div>
      <div class="stat-card stat-2">
        <el-statistic title="点击" :value="stat.summary.clicks" />
      </div>
      <div class="stat-card stat-3">
        <el-statistic title="消耗（元）" :value="Number(stat.summary.cost)" :precision="4" />
      </div>
      <div class="stat-card stat-4">
        <el-statistic title="点击率" :value="stat.summary.ctr" />
      </div>
    </div>

    <el-card class="table-card daily-card" shadow="never">
      <div class="sub-head"><span class="sub-bar"></span>按日数据</div>
      <el-table v-loading="loading" :data="stat?.daily ?? []" empty-text="暂无按日数据" class="daily">
        <el-table-column prop="statDate" label="日期" width="140" />
        <el-table-column prop="impressions" label="曝光" width="120" />
        <el-table-column prop="clicks" label="点击" width="120" />
        <el-table-column prop="cost" label="消耗（元）" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.filter-card {
  animation: mallRise .2s ease both;
}
.filter-card :deep(.el-card__body) { padding: 14px 20px 0; }
.filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}
.filter-form :deep(.el-form-item) {
  max-width: 100%;
  margin-bottom: 14px;
  margin-right: 12px;
}
.filter-form :deep(.el-form-item__content) {
  min-width: 0;
  max-width: 100%;
}
.filter-form :deep(.el-select) { max-width: 100%; }
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin: 20px 0;
}
.stat-card {
  position: relative;
  overflow: hidden;
  padding: 22px 20px 18px;
  border: 1px solid var(--mall-border);
  border-radius: 12px;
  background: #fff;
  box-shadow: var(--mall-shadow);
  transition: transform .2s ease, box-shadow .2s ease;
  animation: mallRise .24s ease both;
}
.stat-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 4px;
  background: linear-gradient(90deg, var(--mall-red), var(--mall-orange));
}
.stat-1::before { background: linear-gradient(90deg, #e1251b, #ff7a45); }
.stat-2::before { background: linear-gradient(90deg, #ff6700, #ffb020); }
.stat-3::before { background: linear-gradient(90deg, #b8140c, #e1251b); }
.stat-4::before { background: linear-gradient(90deg, #e1251b, #ff6700); }
.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, .10);
}
.stat-card :deep(.el-statistic__head) {
  margin-bottom: 8px;
  color: var(--mall-text-2);
  font-size: 13px;
}
.stat-card :deep(.el-statistic__content) {
  color: var(--mall-text);
  font-size: 28px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.sub-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  color: var(--mall-text);
  font-size: 15px;
  font-weight: 700;
}
.sub-bar {
  width: 4px;
  height: 14px;
  border-radius: 2px;
  background: var(--mall-red);
}
@media (max-width: 1023px) {
  .stat-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 767px) {
  .filter-card :deep(.el-card__body) { padding: 12px 14px 0; }
  .stat-card :deep(.el-statistic__content) { font-size: 24px; }
}
@media (max-width: 560px) {
  .stat-grid { grid-template-columns: 1fr; }
}
</style>
