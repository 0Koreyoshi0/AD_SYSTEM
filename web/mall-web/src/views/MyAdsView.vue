<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { AdResubmitPayload, MallAdView } from '../api/mall'
import { useMyAds } from '../composables/useMyAds'
import { statusText } from '../utils/adStatus'

const { rows, loading, error, stale, load, resubmit, startPolling, stopPolling } = useMyAds()

const dialogVisible = ref(false)
const editing = ref<MallAdView | null>(null)
const form = ref({ title: '', creativeUrl: '', bidPrice: 0, budgetTotal: 0 })
const submitting = ref(false)

const isEmpty = computed(() => !loading.value && rows.value.length === 0)

onMounted(() => {
  void load()
  startPolling()
})

onBeforeUnmount(stopPolling)

function canResubmitRow(row: MallAdView): boolean {
  return ['REJECTED', 'OFFLINE'].includes((row.status || '').toUpperCase())
}

function openResubmit(row: MallAdView): void {
  if (!row.detailAvailable) {
    ElMessage.warning('平台已查不到这条广告（可能已被删除），无法重投')
    return
  }
  if (!row.targetJson || !row.creativeUrl || !row.scheduleStart || !row.scheduleEnd) {
    ElMessage.warning('平台数据不完整，请稍后刷新再重投')
    return
  }
  editing.value = row
  form.value = {
    title: row.title,
    creativeUrl: row.creativeUrl,
    bidPrice: row.bidPrice ?? 0,
    budgetTotal: row.budgetTotal ?? 0
  }
  dialogVisible.value = true
}

function parseTarget(json: string | undefined): AdResubmitPayload['target'] {
  try {
    const parsed = JSON.parse(json ?? '{}')
    return {
      categoryIds: parsed.categoryIds ?? [],
      keywords: parsed.keywords ?? [],
      regions: parsed.regions ?? [],
      hours: parsed.hours ?? []
    }
  } catch {
    return { categoryIds: [], keywords: [], regions: [], hours: [] }
  }
}

async function submitResubmit(): Promise<void> {
  const row = editing.value
  if (!row) {
    return
  }
  const changed = form.value.title !== row.title
    || form.value.creativeUrl !== row.creativeUrl
    || form.value.bidPrice !== row.bidPrice
    || form.value.budgetTotal !== row.budgetTotal
  if (!changed) {
    ElMessage.warning('重投必须至少修改标题、创意、出价或预算之一')
    return
  }
  submitting.value = true
  try {
    const payload: AdResubmitPayload = {
      adId: row.platformAdId,
      title: form.value.title.trim(),
      creativeType: row.creativeType ?? 'IMAGE',
      creativeUrl: form.value.creativeUrl.trim(),
      landingUrl: row.landingUrl ?? '',
      billingType: row.billingType ?? 'CPM',
      bidPrice: form.value.bidPrice,
      budgetTotal: form.value.budgetTotal,
      scheduleStart: row.scheduleStart ?? '',
      scheduleEnd: row.scheduleEnd ?? '',
      target: parseTarget(row.targetJson)
    }
    await resubmit(payload)
    ElMessage.success('已重新送审，等待审核结果')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '重新送审失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-card>
    <template #header>
      <div class="head">
        <span>我的广告</span>
        <el-button size="small" @click="load">刷新</el-button>
      </div>
    </template>

    <el-alert
      v-if="stale"
      type="warning"
      :closable="false"
      show-icon
      title="平台暂时不可达，以下状态为上次同步结果"
      class="tip"
    />
    <el-alert v-if="error" type="error" :closable="false" show-icon :title="error" class="tip" />

    <el-table v-loading="loading" :data="rows" empty-text="还没有提交过广告">
      <el-table-column prop="platformAdId" label="广告ID" width="100" />
      <el-table-column prop="title" label="标题" min-width="180" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">{{ statusText(row.status) }}</template>
      </el-table-column>
      <el-table-column label="驳回理由" min-width="160">
        <template #default="{ row }">{{ row.rejectReason || '—' }}</template>
      </el-table-column>
      <el-table-column prop="syncedAt" label="最后同步" min-width="160" />
      <el-table-column label="操作" width="130">
        <template #default="{ row }">
          <el-tooltip
            v-if="canResubmitRow(row)"
            :content="row.detailAvailable ? '改完需重新审核' : '平台已查不到这条广告（可能已被删除），无法重投'"
            placement="top"
          >
            <span>
              <el-button type="primary" link size="small" :disabled="!row.detailAvailable" @click="openResubmit(row)">
                修改并重新送审
              </el-button>
            </span>
          </el-tooltip>
        </template>
      </el-table-column>
    </el-table>
    <p v-if="isEmpty" class="hint">提交后在这里查看审核状态与驳回理由；已驳回/已下线的广告可改完重新送审。</p>

    <el-dialog v-model="dialogVisible" title="修改并重新送审" width="520px">
      <el-form label-width="90px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="128" />
        </el-form-item>
        <el-form-item label="创意链接">
          <el-input v-model="form.creativeUrl" placeholder="https://..." />
        </el-form-item>
        <el-form-item label="出价（元）">
          <el-input-number v-model="form.bidPrice" :min="0.01" :step="0.5" :precision="2" />
        </el-form-item>
        <el-form-item label="预算（元）">
          <el-input-number v-model="form.budgetTotal" :min="10" :step="10" :precision="2" />
        </el-form-item>
      </el-form>
      <p class="hint">已消耗的金额不会退回；剩余额度按「新预算 − 已消耗」重算。重投后需重新审核。</p>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitResubmit">重新送审</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.tip {
  margin-bottom: 12px;
}
.hint {
  color: #909399;
  font-size: 12px;
}
</style>
