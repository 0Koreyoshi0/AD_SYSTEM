<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuth } from './composables/useAuth'

const { isLoggedIn, user, role, logout } = useAuth()
const router = useRouter()

const isAdmin = computed(() => role.value === 'ADMIN')
const isAdvertiser = computed(() => role.value === 'ADVERTISER')
const isPublisher = computed(() => role.value === 'PUBLISHER')

function signOut(): void {
  logout()
  void router.push({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-header class="header">
      <span class="brand">广告平台 · {{ isAdmin ? '管理端' : isAdvertiser ? '广告主工作台' : isPublisher ? '媒体工作台' : '控制台' }}</span>
      <nav class="nav">
        <template v-if="isAdmin">
          <RouterLink to="/">首页</RouterLink>
          <RouterLink to="/audit">广告审核</RouterLink>
          <RouterLink to="/members">会员</RouterLink>
          <RouterLink to="/interest">兴趣档案</RouterLink>
          <RouterLink to="/ads">广告列表</RouterLink>
        </template>
        <template v-else-if="isAdvertiser">
          <RouterLink to="/advertiser/ads">我的广告</RouterLink>
          <RouterLink to="/advertiser/placement">投放配置</RouterLink>
          <RouterLink to="/advertiser/stat">我的数据</RouterLink>
        </template>
        <template v-else-if="isPublisher">
          <RouterLink to="/publisher/slots">我的广告位</RouterLink>
          <RouterLink to="/publisher/stat">我的数据</RouterLink>
          <RouterLink to="/publisher/settlement">结算单</RouterLink>
        </template>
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
