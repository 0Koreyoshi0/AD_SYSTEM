<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <el-card>
    <template #header>短视频站</template>
    <p>视频流、信息流原生广告与贴片广告将在后续任务中接入。</p>
    <RouterLink to="/login"><el-button type="primary">去登录</el-button></RouterLink>
  </el-card>
</template>
