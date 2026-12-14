<script setup lang="ts">
import { onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { listSlots, setSlotStatus } from '../../api/publisher'
import { useSlots } from '../../composables/useSlots'

const slots = useSlots({
  listSlots,
  setSlotStatus,
  notify: (type, message) => {
    if (type === 'error') {
      ElMessage.error(message)
    } else {
      ElMessage.success(message)
    }
  }
})

onMounted(slots.load)
</script>

<template>
  <div>
    <el-card>
      <template #header>
        <div class="bar">
          <span>我的广告位</span>
          <el-button size="small" @click="slots.load">刷新</el-button>
        </div>
      </template>

      <el-alert v-if="slots.error.value" :title="slots.error.value" type="error" :closable="false" show-icon />
      <el-empty v-if="slots.rows.value.length === 0" description="还没有登记广告位" />

      <el-table v-else :data="slots.rows.value" size="small">
        <el-table-column prop="slotCode" label="广告位" width="160" />
        <el-table-column prop="slotName" label="名称" min-width="150" />
        <el-table-column prop="form" label="形式" width="120" />
        <el-table-column prop="capacity" label="单次容量" width="100" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '开放' : '关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="启停" width="110">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" @change="() => slots.toggle(row)" />
          </template>
        </el-table-column>
      </el-table>

      <p class="hint">关闭后该位不再返回任何广告（既不投放也不兜底顶替），页面显示占位素材。</p>
    </el-card>
  </div>
</template>

<style scoped>
.bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.hint {
  margin-top: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
