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
      <div class="header-inner">
        <div class="brand">
          <span class="brand-mark" aria-hidden="true">今</span>
          <span class="brand-text">
            <span class="brand-name">今日快讯</span>
            <span class="brand-sub">每日新鲜资讯</span>
          </span>
        </div>
        <nav class="nav">
          <RouterLink to="/">首页</RouterLink>
        </nav>
        <div class="right">
          <span v-if="isLoggedIn" class="who">
            <span class="avatar" aria-hidden="true">{{ (user?.name || '读').slice(0, 1) }}</span>
            <span class="who-name">{{ user?.name }}</span>
          </span>
          <el-button v-if="isLoggedIn" class="logout-btn" size="small" @click="signOut">退出</el-button>
          <RouterLink v-else to="/login" class="login-link"><el-button class="login-btn" size="small" type="primary">登录</el-button></RouterLink>
        </div>
      </div>
    </el-header>
    <el-main class="main">
      <RouterView />
    </el-main>
  </el-container>
</template>

<style>
:root {
  --news-red: #e1251b;
  --news-red-dark: #b8140c;
  --news-red-soft: #fff1ef;
  --news-orange: #ff6700;
  --news-bg: #f5f6f8;
  --news-text: #1f2329;
  --news-text-2: #6b7280;
  --news-text-3: #9ca3af;
  --news-border: #e8eaed;
  --news-radius: 14px;
  --news-shadow: 0 4px 16px rgba(0, 0, 0, .05);
  --news-shadow-hover: 0 12px 28px rgba(0, 0, 0, .12);
  --news-font: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", "Helvetica Neue", Arial, sans-serif;

  --el-color-primary: #e1251b;
  --el-color-primary-light-3: #ea574d;
  --el-color-primary-light-5: #f08880;
  --el-color-primary-light-7: #f6b8b3;
  --el-color-primary-light-8: #f9d3cf;
  --el-color-primary-light-9: #fce8e6;
  --el-color-primary-dark-2: #b8140c;
  --el-border-radius-base: 8px;
  --el-border-radius-small: 6px;
  --el-font-family: var(--news-font);
  --el-text-color-primary: #1f2329;
  --el-text-color-regular: #374151;
  --el-text-color-secondary: #6b7280;
  --el-border-color: #e8eaed;
  --el-border-color-light: #eef0f2;
  --el-fill-color-light: #fafafa;
  --el-bg-color-page: #f5f6f8;
}

html, body, #app { min-height: 100%; }
body {
  margin: 0;
  background: var(--news-bg);
  color: var(--news-text);
  font-family: var(--news-font);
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
  --el-button-bg-color: var(--news-red);
  --el-button-border-color: var(--news-red);
  --el-button-hover-bg-color: var(--news-red-dark);
  --el-button-hover-border-color: var(--news-red-dark);
  --el-button-active-bg-color: var(--news-red-dark);
  --el-button-active-border-color: var(--news-red-dark);
}
.el-input__wrapper, .el-textarea__inner {
  border-radius: 10px;
  transition: box-shadow .18s ease, background-color .18s ease;
}
.el-input__wrapper.is-focus, .el-textarea__inner:focus {
  box-shadow: 0 0 0 1px var(--news-red) inset, 0 0 0 3px rgba(225, 37, 27, .10);
}
.el-input__inner::placeholder, .el-textarea__inner::placeholder { color: #b9bec7; }
.el-card {
  border-radius: var(--news-radius);
  border: 1px solid var(--news-border);
  box-shadow: var(--news-shadow);
}
.el-card__header { border-bottom: 1px solid #f0f1f3; }
.el-empty { padding: 44px 0; }
.el-empty__description p { color: var(--news-text-3); }
.el-loading-mask { border-radius: inherit; }
.el-message { border-radius: 10px; box-shadow: var(--news-shadow); }

/* 登录/注册页：隐藏滚动条，注册页禁止滚动（懒加载直达也生效） */
html:has(.login-page),
html:has(.register-page) { scrollbar-width: none; }
html:has(.login-page)::-webkit-scrollbar,
html:has(.register-page)::-webkit-scrollbar { display: none; }
html:has(.register-page) { overflow: hidden; }

@keyframes newsRise {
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
  background: var(--news-bg);
}
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  height: auto;
  padding: 0;
  border-bottom: 1px solid var(--news-border);
  background: #fff;
  box-shadow: 0 2px 10px rgba(0, 0, 0, .04);
}
.header-inner {
  display: flex;
  align-items: center;
  gap: 32px;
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
.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 10px;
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
  color: var(--news-text);
  font-size: 21px;
  font-weight: 800;
  letter-spacing: 1px;
}
.brand-sub {
  margin-top: 3px;
  color: var(--news-red);
  font-size: 10px;
  letter-spacing: 1px;
}
.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
  height: 64px;
}
.nav a {
  position: relative;
  display: flex;
  align-items: center;
  height: 64px;
  padding: 0 14px;
  color: #374151;
  font-size: 20px;
  font-weight: 600;
  text-decoration: none;
  transition: color .2s ease;
}
.nav a::after {
  content: '';
  position: absolute;
  left: 14px;
  right: 14px;
  bottom: 10px;
  height: 3px;
  border-radius: 3px;
  background: var(--news-red);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform .2s ease;
}
.nav a:hover { color: var(--news-red); }
.nav a:hover::after,
.nav a.router-link-exact-active::after { transform: scaleX(1); }
.nav a.router-link-exact-active { color: var(--news-red); }
.right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.who {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px 4px 4px;
  border: 1px solid #eef0f2;
  border-radius: 999px;
  background: #f7f8fa;
  color: #4b5563;
  font-size: 13px;
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: linear-gradient(135deg, #e1251b, #ff6700);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}
.who-name {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.login-btn.el-button {
  height: 36px;
  padding: 0 24px;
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
  border-color: var(--news-red);
  color: var(--news-red);
  background: #fff;
}
.logout-btn.el-button:hover,
.logout-btn.el-button:focus {
  border-color: var(--news-red);
  color: var(--news-red-dark);
  background: var(--news-red-soft);
}
.main {
  flex: 1;
  padding: 0;
}
@media (max-width: 767px) {
  .header-inner { gap: 10px; padding: 0 12px; }
  .brand { gap: 8px; }
  .brand-mark { width: 32px; height: 32px; border-radius: 8px; font-size: 17px; }
  .brand-name { font-size: 17px; letter-spacing: 0; }
  .brand-sub { display: none; }
  .nav { height: 64px; }
  .nav a { padding: 0 8px; font-size: 17px; }
  .nav a::after { left: 8px; right: 8px; }
  .login-btn.el-button { height: 32px; padding: 0 16px; font-size: 13px; letter-spacing: 0; }
  .right { gap: 6px; }
  .who { padding: 3px 8px 3px 3px; font-size: 12px; }
  .who-name { max-width: 66px; }
  .avatar { width: 24px; height: 24px; font-size: 11px; }
}
@media (max-width: 480px) {
  .who-name { display: none; }
  .who { padding: 3px; }
}
</style>
