<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAdCreate } from '../composables/useAdCreate'

const router = useRouter()
const { model, submitting, submitForm } = useAdCreate({
  notify: (level, message) => ElMessage[level](message),
  onSuccess: () => {
    void router.push('/ads')
  }
})
</script>

<template>
  <el-card>
    <template #header>发布广告</template>
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="提交后进入待审状态；预算不能低于 10 元，审核通过才开始投放。"
      class="tip"
    />
    <el-form label-width="96px" style="max-width: 640px" @submit.prevent>
      <el-form-item label="广告标题">
        <el-input v-model="model.title" placeholder="旗舰手机限时特惠" />
      </el-form-item>
      <el-form-item label="素材地址">
        <el-input v-model="model.creativeUrl" placeholder="https://picsum.photos/seed/x/300/250" />
      </el-form-item>
      <el-form-item label="落地页">
        <el-input v-model="model.landingUrl" placeholder="http://127.0.0.1:8080/product/1" />
      </el-form-item>
      <el-form-item label="计费方式">
        <el-radio-group v-model="model.billingType">
          <el-radio-button value="CPM">CPM（按千次曝光）</el-radio-button>
          <el-radio-button value="CPC">CPC（按点击）</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="出价">
        <el-input-number v-model="model.bidPrice" :min="0.01" :step="1" :precision="2" />
        <span class="hint">CPM 为千次曝光单价，CPC 为单次点击单价</span>
      </el-form-item>
      <el-form-item label="总预算">
        <el-input-number v-model="model.budgetTotal" :min="10" :step="50" :precision="2" />
        <span class="hint">最低 10 元</span>
      </el-form-item>
      <el-form-item label="投放时间">
        <el-date-picker v-model="model.scheduleStart" type="datetime" placeholder="开始" />
        <el-date-picker v-model="model.scheduleEnd" type="datetime" placeholder="结束" />
      </el-form-item>
      <el-form-item label="定向类目">
        <el-input v-model="model.categoryIds" placeholder="类目 ID，逗号分隔，如 4,6" />
      </el-form-item>
      <el-form-item label="定向关键词">
        <el-input v-model="model.keywords" placeholder="手机,耳机" />
      </el-form-item>
      <el-form-item label="定向地域">
        <el-input v-model="model.regions" placeholder="上海,北京" />
      </el-form-item>
      <el-form-item label="定向时段">
        <el-input v-model="model.hours" placeholder="9,10,20（24 小时制）" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="submitting" @click="submitForm">提交审核</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<style scoped>
.tip {
  margin-bottom: 16px;
}
.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
