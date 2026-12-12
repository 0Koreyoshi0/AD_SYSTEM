<script setup lang="ts">
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuth } from './composables/useAuth'

const { isLoggedIn, user, logout } = useAuth()
const router = useRouter()

function signOut(): void {
  logout()
  void router.push({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-header class="header">
      <span class="brand">广告平台 · 管理端</span>
      <nav class="nav">
        <RouterLink to="/">首页</RouterLink>
        <RouterLink to="/audit">广告审核</RouterLink>
        <RouterLink to="/members">会员</RouterLink>
        <RouterLink to="/interest">兴趣档案</RouterLink>
        <RouterLink to="/ads">广告列表</RouterLink>
      </nav>
      <div class="right">
        <span v-if="isLoggedIn" class="who">{{ user?.name }}（{{ user?.role }}）</span>
        <el-button v-if="isLoggedIn" size="small" @click="signOut">退出</el-button>
        <RouterLink v-else to="/login"><el-button size="small" type="primary">登录</el-button></RouterLink>
      </div>
    </el-header>
    <el-main>
      <RouterView />
    </el-main>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100vh;
}
.header {
  display: flex;
  align-items: center;
  gap: 24px;
  border-bottom: 1px solid #e5e7eb;
  background: #fff;
}
.brand {
  font-size: 18px;
  font-weight: 600;
}
.nav {
  display: flex;
  gap: 16px;
  flex: 1;
}
.nav a {
  color: #303133;
  text-decoration: none;
}
.nav a.router-link-active {
  color: #409eff;
  font-weight: 600;
}
.right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.who {
  color: #606266;
  font-size: 13px;
}
</style>
