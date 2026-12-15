<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuth } from './composables/useAuth'

const { isLoggedIn, user, logout, hasRole } = useAuth()
const router = useRouter()
/** 商家才看得到商品管理/广告投放入口；未登录与消费者只保留商品栏 */
const isMerchant = computed(() => hasRole('MERCHANT'))

function signOut(): void {
  logout()
  void router.push({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="header-inner">
        <div class="brand">
          <span class="logo" aria-hidden="true">优</span>
          <span class="brand-text">
            <span class="brand-name">优选商城</span>
            <span class="brand-sub">品质电商</span>
          </span>
        </div>
        <nav class="nav">
          <RouterLink class="nav-home" to="/">商品</RouterLink>
          <RouterLink v-if="isMerchant" to="/products">我的商品</RouterLink>
          <RouterLink v-if="isMerchant" to="/ad/create">发布广告</RouterLink>
          <RouterLink v-if="isMerchant" to="/ad/my">我的广告</RouterLink>
          <RouterLink v-if="isMerchant" to="/ads">效果看板</RouterLink>
        </nav>
        <div class="right">
          <template v-if="isLoggedIn">
            <div class="user-chip">
              <span class="avatar" aria-hidden="true">{{ (user?.name || '优').slice(0, 1) }}</span>
              <span class="who">{{ user?.name }}（{{ user?.role }}）</span>
            </div>
            <el-button class="logout-btn" size="small" @click="signOut">退出</el-button>
          </template>
          <RouterLink v-else to="/login"><el-button class="login-btn" type="primary">登录</el-button></RouterLink>
        </div>
      </div>
    </el-header>
    <el-main class="main">
      <RouterView />
    </el-main>
  </el-container>
</template>

<style>
html:root {
  --mall-red: #e1251b;
  --mall-red-dark: #b8140c;
  --mall-orange: #ff6700;
  --mall-bg: #f5f5f5;
  --mall-text: #1f2329;
  --mall-text-2: #6b7280;
  --mall-border: #e8e8e8;
  --mall-radius: 12px;
  --mall-shadow: 0 4px 16px rgba(0, 0, 0, .06);
  --mall-shadow-hover: 0 12px 28px rgba(0, 0, 0, .12);
  --mall-font: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", "Helvetica Neue", Arial, sans-serif;

  --el-color-primary: #e1251b;
  --el-color-primary-light-3: #ea574d;
  --el-color-primary-light-5: #f08880;
  --el-color-primary-light-7: #f6b8b3;
  --el-color-primary-light-8: #f9d3cf;
  --el-color-primary-light-9: #fce8e6;
  --el-color-primary-dark-2: #b8140c;
  --el-border-radius-base: 8px;
  --el-border-radius-small: 6px;
  --el-font-family: var(--mall-font);
  --el-text-color-primary: #1f2329;
  --el-text-color-regular: #374151;
  --el-text-color-secondary: #6b7280;
  --el-border-color: #e8e8e8;
  --el-border-color-light: #eef0f2;
  --el-fill-color-light: #fafafa;
  --el-bg-color-page: #f5f5f5;
}

html, body, #app { min-height: 100%; }
body {
  margin: 0;
  background: var(--mall-bg);
  color: var(--mall-text);
  font-family: var(--mall-font);
  font-size: 14px;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

/* Element Plus 主题统一 */
.el-button {
  border-radius: 8px;
  font-weight: 500;
  transition: color .18s ease, background-color .18s ease, border-color .18s ease, box-shadow .18s ease;
}
.el-button.el-button--primary {
  --el-button-bg-color: var(--mall-red);
  --el-button-border-color: var(--mall-red);
  --el-button-hover-bg-color: var(--mall-red-dark);
  --el-button-hover-border-color: var(--mall-red-dark);
  --el-button-active-bg-color: var(--mall-red-dark);
  --el-button-active-border-color: var(--mall-red-dark);
}
.el-button.el-button--primary.is-link, .el-button.el-button--primary.is-text {
  --el-button-text-color: var(--mall-red);
  --el-button-hover-link-text-color: var(--mall-red-dark);
}
.el-input__wrapper, .el-select__wrapper, .el-textarea__inner {
  border-radius: 8px;
  transition: box-shadow .18s ease;
}
.el-input__wrapper.is-focus, .el-select__wrapper.is-focused, .el-textarea__inner:focus {
  box-shadow: 0 0 0 1px var(--mall-red) inset, 0 0 0 3px rgba(225, 37, 27, .10);
}
.el-input__inner::placeholder, .el-textarea__inner::placeholder { color: #b9bec7; }
.el-card {
  border-radius: var(--mall-radius);
  border: 1px solid var(--mall-border);
  box-shadow: var(--mall-shadow);
}
.el-card__header { border-bottom: 1px solid #f0f1f3; font-weight: 600; }
.el-table {
  --el-table-header-bg-color: #fafafa;
  --el-table-header-text-color: #4b5563;
  --el-table-row-hover-bg-color: #fff6f5;
  --el-table-border-color: #eef0f2;
  --el-table-text-color: #374151;
  border-radius: 10px;
}
.el-table th.el-table__cell { font-weight: 600; background: #fafafa; }
.el-table .el-table__cell { padding: 12px 0; }
.el-dialog {
  border-radius: 14px;
  overflow: hidden;
  max-width: calc(100vw - 32px);
}
.el-dialog__header { margin-right: 0; padding: 20px 24px 12px; border-bottom: 1px solid #f0f1f3; }
.el-dialog__title { font-weight: 600; color: var(--mall-text); }
.el-dialog__body { padding: 20px 24px; }
.el-dialog__footer { padding: 12px 24px 20px; }
.el-alert { border-radius: 10px; padding: 12px 16px; align-items: flex-start; }
.el-message { border-radius: 10px; box-shadow: var(--mall-shadow); }
.el-pagination .el-pager li { border-radius: 6px; }
.el-statistic__head { color: var(--mall-text-2); font-size: 13px; margin-bottom: 6px; }
.el-statistic__content { font-family: var(--mall-font); font-variant-numeric: tabular-nums; font-weight: 700; }
.el-loading-mask { border-radius: inherit; }

/* 登录/注册页：隐藏滚动条（含“始终显示滚动条”设置下的空轨道），注册页禁止滚动 */
html:has(.login-page),
html:has(.register-page) { scrollbar-width: none; }
html:has(.login-page)::-webkit-scrollbar,
html:has(.register-page)::-webkit-scrollbar { display: none; }
html:has(.register-page) { overflow: hidden; }

/* 统一页面骨架 */
.mall-page { max-width: 1200px; margin: 0 auto; padding: 24px 20px 56px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; flex-wrap: wrap; margin-bottom: 20px; }
.page-title { margin: 0; font-size: 24px; line-height: 1.3; font-weight: 700; color: var(--mall-text); letter-spacing: .5px; }
.page-sub { margin: 6px 0 0; color: var(--mall-text-2); font-size: 13px; }
.page-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.head-badge { display: inline-flex; align-items: center; padding: 6px 12px; border-radius: 999px; background: #fff1ef; color: var(--mall-red); font-size: 12px; font-weight: 600; letter-spacing: .5px; }
.table-card { overflow: hidden; animation: mallRise .22s ease both; }
.table-card .el-card__body { padding: 16px 20px 20px; }
.edit-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 20px; align-items: start; }
.form-card { animation: mallRise .22s ease both; }
.form-card .el-card__body { padding: 26px 28px; }
.side-card {
  position: sticky;
  top: 88px;
  padding: 22px 20px;
  background: #fff;
  border: 1px solid var(--mall-border);
  border-radius: var(--mall-radius);
  box-shadow: var(--mall-shadow);
  animation: mallRise .24s ease both;
}
.side-card h3 { display: flex; align-items: center; gap: 8px; margin: 0 0 14px; font-size: 15px; font-weight: 700; color: var(--mall-text); }
.side-card h3::before { content: ''; width: 4px; height: 14px; border-radius: 2px; background: var(--mall-red); }
@media (max-width: 900px) {
  .edit-layout { grid-template-columns: 1fr; }
  .side-card { position: static; }
}
@media (max-width: 767px) {
  .mall-page { padding: 16px 14px 40px; }
  .page-title { font-size: 20px; }
  .form-card .el-card__body { padding: 18px 16px; }
  .table-card .el-card__body { padding: 10px 10px 14px; }
}

@keyframes mallRise {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: .01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: .01ms !important;
    scroll-behavior: auto !important;
  }
}
</style>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--mall-bg);
}
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  height: auto;
  padding: 0;
  border-bottom: 1px solid var(--mall-border);
  background: #fff;
  box-shadow: 0 2px 10px rgba(0, 0, 0, .04);
}
.header-inner {
  display: flex;
  align-items: center;
  gap: 28px;
  max-width: 1200px;
  height: 64px;
  margin: 0 auto;
  padding: 0 20px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 9px;
  background: linear-gradient(135deg, #e1251b, #ff6700);
  color: #fff;
  font-size: 20px;
  font-weight: 800;
  box-shadow: 0 4px 10px rgba(225, 37, 27, .25);
}
.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}
.brand-name {
  font-size: 19px;
  font-weight: 700;
  color: var(--mall-text);
  letter-spacing: 1px;
}
.brand-sub {
  margin-top: 2px;
  color: var(--mall-red);
  font-size: 10px;
  letter-spacing: 2px;
}
.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
  white-space: nowrap;
  scrollbar-width: none;
}
.nav::-webkit-scrollbar { display: none; }
.nav a {
  position: relative;
  display: flex;
  align-items: center;
  flex-shrink: 0;
  height: 64px;
  padding: 0 12px;
  color: #374151;
  font-size: 14px;
  font-weight: 500;
  text-decoration: none;
  transition: color .2s ease;
}
.nav a::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 10px;
  height: 2px;
  border-radius: 2px;
  background: var(--mall-red);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform .2s ease;
}
.nav .nav-home {
  font-size: 20px;
  font-weight: 600;
}
.nav a:hover { color: var(--mall-red); }
.nav a:hover::after,
.nav a.router-link-exact-active::after { transform: scaleX(1); }
.nav a.router-link-exact-active {
  color: var(--mall-red);
  font-weight: 600;
}
.right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border: 1px solid #eef0f2;
  border-radius: 999px;
  background: #f7f7f8;
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: linear-gradient(135deg, #e1251b, #ff6700);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}
.who {
  max-width: 180px;
  overflow: hidden;
  color: #4b5563;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.login-btn.el-button {
  height: 38px;
  padding: 0 26px;
  border-radius: 999px;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 1px;
  box-shadow: 0 6px 14px -6px rgba(225, 37, 27, .5);
  transition: transform .18s ease, box-shadow .18s ease, background-color .18s ease;
}
.login-btn.el-button:hover {
  transform: translateY(-1px);
  box-shadow: 0 8px 18px -6px rgba(225, 37, 27, .55);
}
.logout-btn.el-button {
  border-radius: 999px;
  border-color: var(--mall-red);
  color: var(--mall-red);
  background: #fff;
}
.logout-btn.el-button:hover,
.logout-btn.el-button:focus {
  border-color: var(--mall-red);
  color: var(--mall-red-dark);
  background: #fff1ef;
}
.main {
  flex: 1;
  padding: 0;
}
@media (max-width: 767px) {
  .header-inner { gap: 10px; padding: 0 12px; }
  .brand { gap: 8px; }
  .logo { width: 32px; height: 32px; font-size: 17px; }
  .brand-name { font-size: 16px; letter-spacing: 0; }
  .brand-sub { display: none; }
  .nav a { padding: 0 8px; font-size: 13px; }
  .nav .nav-home { font-size: 17px; }
  .nav a::after { left: 8px; right: 8px; }
  .login-btn.el-button { height: 34px; padding: 0 18px; font-size: 13px; letter-spacing: 0; }
  .right { gap: 6px; }
  .who { max-width: 80px; }
  .avatar { width: 26px; height: 26px; font-size: 12px; }
}
@media (max-width: 560px) {
  .who { display: none; }
  .user-chip { padding: 3px; }
}
</style>
