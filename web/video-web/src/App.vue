<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
import { useAuth } from './composables/useAuth'

const { isLoggedIn, user, logout } = useAuth()
</script>

<template>
  <el-container class="layout">
    <el-header class="header">
      <span class="brand">短视频站</span>
      <nav class="nav">
        <RouterLink to="/">推荐</RouterLink>
      </nav>
      <div class="right">
        <span v-if="isLoggedIn" class="who">{{ user?.name }}</span>
        <el-button v-if="isLoggedIn" size="small" @click="logout">退出</el-button>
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
  background: #0f1115;
}
.header {
  display: flex;
  align-items: center;
  gap: 24px;
  border-bottom: 1px solid #2a2f3a;
  background: #161a21;
}
.brand {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
}
.nav {
  flex: 1;
}
.nav a {
  color: #d0d5dd;
  text-decoration: none;
}
.right {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #d0d5dd;
}
.who {
  font-size: 13px;
}
</style>
