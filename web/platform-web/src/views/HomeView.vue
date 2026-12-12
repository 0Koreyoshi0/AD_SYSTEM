<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <el-card>
    <template #header>广告平台管理端</template>
    <p>会员管理、广告审核、兴趣档案将在后续任务中接入。</p>
    <RouterLink to="/login"><el-button type="primary">去登录</el-button></RouterLink>
  </el-card>
</template>
