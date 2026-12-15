<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAudit } from '../composables/useAudit'
import type { AdRow } from '../api/admin'

const { rows, loading, error, load, approve, reject } = useAudit({
  notify: (level, message) => ElMessage[level](message)
})

const dialogVisible = ref(false)
const current = ref<AdRow | null>(null)
const reason = ref('')

onMounted(() => {
  void load()
})

function openReject(row: AdRow): void {
  current.value = row
  reason.value = ''
  dialogVisible.value = true
}

async function confirmReject(): Promise<void> {
  if (!current.value) {
    return
  }
  const ok = await reject(current.value.id, reason.value)
  if (ok) {
    dialogVisible.value = false
  }
}

async function pass(row: AdRow): Promise<void> {
  await approve(row.id)
}
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">广告审核</h1>
        <p class="page-sub">待审列表、素材预览、通过 / 驳回（理由必填）</p>
      </div>
      <div class="page-actions">
        <el-button @click="load()">刷新</el-button>
      </div>
    </div>

    <el-card class="table-card" shadow="never">
      <div class="section-head">
        <h2 class="section-title">待审广告</h2>
      </div>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" class="mb" />

      <el-table v-loading="loading" :data="rows" empty-text="暂无待审广告">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="160" />
        <el-table-column prop="billingType" label="计费" width="90" />
        <el-table-column prop="bidPrice" label="出价" width="90" />
        <el-table-column prop="budgetRemaining" label="余额" width="100" />
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <el-button type="success" size="small" @click="pass(row)">通过</el-button>
            <el-button type="danger" size="small" @click="openReject(row)">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" title="驳回广告" width="420px">
      <p class="tip">驳回理由必填，会写入审核日志并回传给投放方。</p>
      <el-input v-model="reason" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="例如：素材含二维码，不符合投放规范" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="danger" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.mb {
  margin-bottom: 14px;
}
.tip {
  margin: 0 0 10px;
  color: var(--pt-text-3);
  font-size: 13px;
  line-height: 1.6;
}
</style>
