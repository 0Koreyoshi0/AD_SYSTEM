<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { publisherRevenue, type RevenueView } from '../api/video'

const view = ref<RevenueView | null>(null)
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    view.value = await publisherRevenue()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载收益失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <el-card v-loading="loading" class="page">
    <template #header>
      <div class="head">
        <span>贴片广告收益</span>
        <el-button size="small" @click="load">刷新</el-button>
      </div>
    </template>
    <el-alert
      v-if="view?.stale"
      type="warning"
      :closable="false"
      show-icon
      title="平台暂不可达，以下为上次缓存数据"
      class="tip"
    />
    <el-statistic title="累计收益（元）" :value="Number(view?.total ?? 0)" :precision="4" />
    <el-table :data="view?.records ?? []" empty-text="暂无收益记录" class="table">
      <el-table-column prop="statDate" label="日期" width="140" />
      <el-table-column prop="impressions" label="曝光" width="120" />
      <el-table-column prop="clicks" label="点击" width="120" />
      <el-table-column prop="revenue" label="收益（元）" />
    </el-table>
  </el-card>
</template>

<style scoped>
.page {
  background: #fff;
}
.head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.tip {
  margin-bottom: 12px;
}
.table {
  margin-top: 16px;
}
</style>
