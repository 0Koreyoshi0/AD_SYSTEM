<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <el-card>
    <template #header>优选商城</template>
    <p>电商站前端脚手架已就绪：商品浏览、发布广告、效果看板将在后续任务中接入。</p>
    <RouterLink to="/login"><el-button type="primary">去登录</el-button></RouterLink>
  </el-card>
</template>
