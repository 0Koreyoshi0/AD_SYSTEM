<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <el-card>
    <template #header>今日新闻</template>
    <p>文章列表、广告位（横幅 + 侧栏）与收益看板将在后续任务中接入。</p>
    <RouterLink to="/login"><el-button type="primary">去登录</el-button></RouterLink>
  </el-card>
</template>
