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
  <div class="mall-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">我的广告</h1>
        <p class="page-sub">查看广告审核进度与投放状态，支持修改后重新送审</p>
      </div>
      <div class="page-actions">
        <el-button @click="load">刷新</el-button>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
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
          <template #default="{ row }">
            <span class="status-pill" :class="'st-' + ((row.status || '') + '').toLowerCase()">
              <i class="status-dot"></i>{{ statusText(row.status) }}
            </span>
          </template>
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
  </div>
</template>

<style scoped>
.tip { margin-bottom: 12px; }
.hint {
  margin: 12px 4px 0;
  color: var(--mall-text-2);
  font-size: 12px;
  line-height: 1.7;
}
.el-dialog .hint { margin: 4px 0 0; }
.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.5;
  white-space: nowrap;
  background: #f3f4f6;
  color: #6b7280;
}
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  flex-shrink: 0;
}
.status-pill.st-auditing { background: #eef5ff; color: #1d6fd8; }
.status-pill.st-online { background: #eafaf1; color: #0f9d58; }
.status-pill.st-rejected { background: #fef0ef; color: #d92d20; }
.status-pill.st-offline { background: #f3f4f6; color: #6b7280; }
.status-pill.st-draft,
.status-pill.st-exhausted,
.status-pill.st-expired { background: #f3f4f6; color: #6b7280; }
.table-card :deep(.el-button.is-link) { padding: 4px 2px; }
</style>
