<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { offlineMyAd, pageMyAds, type MyAdRow } from '../../api/advertiser'
import { useAuth } from '../../composables/useAuth'

const { user } = useAuth()
const rows = ref<MyAdRow[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref('')
const loading = ref(false)
const error = ref('')

const statusText: Record<string, string> = {
  DRAFT: '草稿',
  AUDITING: '审核中',
  REJECTED: '已驳回',
  ONLINE: '投放中',
  OFFLINE: '已下线',
  EXHAUSTED: '预算耗尽',
  EXPIRED: '已过期'
}

const isEmpty = computed(() => !loading.value && rows.value.length === 0)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const data = await pageMyAds(status.value || undefined, page.value, size.value)
    rows.value = data.records
    total.value = data.total
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

async function offline(row: MyAdRow): Promise<void> {
  try {
    await offlineMyAd(row.adId)
    ElMessage.success('已下线')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : String(e))
  }
}

onMounted(load)
</script>

<template>
  <div>
    <el-card>
      <template #header>
        <div class="bar">
          <span>我的广告（{{ user?.name }}）</span>
          <div class="filters">
            <el-select v-model="status" placeholder="全部状态" clearable style="width: 140px" @change="load">
              <el-option v-for="(label, key) in statusText" :key="key" :label="label" :value="key" />
            </el-select>
            <el-button @click="load">刷新</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
      <el-empty v-if="isEmpty" description="还没有广告，先从商城站提交素材" />

      <el-table v-else v-loading="loading" :data="rows" size="small">
        <el-table-column prop="adId" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ statusText[row.status] ?? row.status }}</template>
        </el-table-column>
        <el-table-column prop="bidPrice" label="出价" width="90" />
        <el-table-column prop="budgetRemaining" label="预算余额" width="110" />
        <el-table-column label="投放位置" min-width="180">
          <template #default="{ row }">
            <el-tag v-for="code in row.slotCodes" :key="code" size="small" class="slot-tag">{{ code }}</el-tag>
            <span v-if="!row.slotCodes || row.slotCodes.length === 0" class="muted">未配置（不会投放）</span>
          </template>
        </el-table-column>
        <el-table-column label="驳回原因" min-width="140">
          <template #default="{ row }">{{ row.rejectReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="$router.push({ name: 'placement', query: { adId: row.adId } })">
              投放配置
            </el-button>
            <el-button v-if="row.status === 'ONLINE'" size="small" type="danger" link @click="offline(row)">
              下线
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-if="total > size"
        v-model:current-page="page"
        class="pager"
        layout="prev, pager, next"
        :page-size="size"
        :total="total"
        @current-change="load"
      />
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
.slot-tag {
  margin-right: 4px;
}
.muted {
  color: #909399;
  font-size: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
