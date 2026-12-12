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
      <span class="brand">短视频站</span>
      <nav class="nav">
        <RouterLink to="/">推荐</RouterLink>
        <RouterLink to="/revenue">收益</RouterLink>
      </nav>
      <div class="right">
        <span v-if="isLoggedIn" class="who">{{ user?.name }}</span>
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
  background: #f5f7fa;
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
  flex: 1;
  display: flex;
  gap: 16px;
}
.nav a {
  color: #303133;
  text-decoration: none;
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
