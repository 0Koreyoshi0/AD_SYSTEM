<script setup lang="ts">
import { RouterLink } from 'vue-router'

const entries = [
  { to: '/audit', title: '广告审核', desc: '待审列表、素材预览、通过 / 驳回（理由必填）' },
  { to: '/members', title: '会员管理', desc: '各站点注册会员与绑定状态' },
  { to: '/interest', title: '兴趣档案', desc: '按全局 UID 查询标签权重，支持人工增删改' },
  { to: '/ads', title: '广告列表', desc: '按状态筛选，可强制下线' }
]
</script>

<template>
  <div class="cards">
    <el-card v-for="entry in entries" :key="entry.to" class="card" shadow="hover">
      <template #header>{{ entry.title }}</template>
      <p class="desc">{{ entry.desc }}</p>
      <RouterLink :to="entry.to"><el-button type="primary" plain>进入</el-button></RouterLink>
    </el-card>
  </div>
</template>

<style scoped>
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}
.desc {
  color: #606266;
  min-height: 44px;
}
</style>
