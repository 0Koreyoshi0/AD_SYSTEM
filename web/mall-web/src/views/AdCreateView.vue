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
  <div class="mall-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">发布广告</h1>
        <p class="page-sub">设置创意与投放条件，提交后等待平台审核</p>
      </div>
      <span class="head-badge">广告投放</span>
    </div>
    <div class="edit-layout">
      <el-card class="form-card" shadow="never">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="提交后进入待审状态；预算不能低于 10 元，审核通过才开始投放。"
          class="tip"
        />
        <el-form class="form" label-width="96px" @submit.prevent>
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
      <aside class="side-card">
        <h3>投放流程</h3>
        <ol class="steps">
          <li>
            <span class="step-no">1</span>
            <div>
              <strong>提交创意</strong>
              <p>填写标题、素材地址与落地页。</p>
            </div>
          </li>
          <li>
            <span class="step-no">2</span>
            <div>
              <strong>平台审核</strong>
              <p>审核通过后广告开始投放。</p>
            </div>
          </li>
          <li>
            <span class="step-no">3</span>
            <div>
              <strong>查看效果</strong>
              <p>在效果看板跟踪曝光与点击。</p>
            </div>
          </li>
        </ol>
        <div class="side-note">预算最低 10 元，出价请按所选计费方式填写对应单价。</div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.form { max-width: 680px; }
.tip { margin-bottom: 20px; }
.hint {
  margin-left: 12px;
  color: var(--mall-text-2);
  font-size: 12px;
}
.form :deep(.el-date-editor.el-input) { max-width: 100%; }
.form :deep(.el-input-number) { max-width: 100%; }
.steps {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.steps li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.step-no {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #fff1ef;
  color: var(--mall-red);
  font-size: 12px;
  font-weight: 700;
}
.steps strong {
  display: block;
  margin-bottom: 2px;
  color: var(--mall-text);
  font-size: 13px;
  font-weight: 600;
}
.steps p {
  margin: 0;
  color: var(--mall-text-2);
  font-size: 12px;
  line-height: 1.6;
}
.side-note {
  margin-top: 20px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #fff7f5;
  color: #9a4a43;
  font-size: 12px;
  line-height: 1.7;
}
@media (max-width: 767px) {
  .hint { margin-left: 0; margin-top: 4px; width: 100%; }
}
</style>
