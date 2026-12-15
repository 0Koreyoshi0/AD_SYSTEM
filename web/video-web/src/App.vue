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
          <span class="logo" aria-hidden="true">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="none">
              <rect x="2.5" y="4.5" width="19" height="15" rx="4" fill="rgba(255,255,255,.18)" />
              <path d="M10 9.2v5.6l5-2.8-5-2.8Z" fill="#fff" />
            </svg>
          </span>
          <span class="brand-text">
            <span class="brand-name">短视频站</span>
            <span class="brand-sub">VIDEO</span>
          </span>
        </div>
        <nav class="nav">
          <RouterLink to="/">推荐</RouterLink>
        </nav>
        <div class="right">
          <template v-if="isLoggedIn">
            <div class="user-chip">
              <span class="avatar" aria-hidden="true">{{ (user?.name || '视').slice(0, 1) }}</span>
              <span class="who">{{ user?.name }}</span>
            </div>
            <el-button class="logout-btn" size="small" @click="signOut">退出</el-button>
          </template>
          <RouterLink v-else to="/login"><el-button class="login-btn" size="small" type="primary">登录</el-button></RouterLink>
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
  --video-ink: #161823;
  --video-ink-hover: #2b2e3a;
  --video-ink-soft: #f2f3f5;
  --video-accent: #00b8c4;
  --video-accent-dark: #008a94;
  --video-accent-soft: #e6f8f9;
  --video-bg: #f4f5f7;
  --video-card: #ffffff;
  --video-text: #18191c;
  --video-text-2: #61666d;
  --video-text-3: #9499a0;
  --video-border: #e8eaee;
  --video-radius: 12px;
  --video-shadow: 0 2px 10px rgba(24, 25, 28, .05);
  --video-shadow-hover: 0 12px 28px rgba(24, 25, 28, .12);
  --video-font: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", "Helvetica Neue", Arial, sans-serif;

  --el-color-primary: #161823;
  --el-color-primary-light-3: #3b3e4a;
  --el-color-primary-light-5: #6d707c;
  --el-color-primary-light-7: #b0b2ba;
  --el-color-primary-light-8: #d6d7dc;
  --el-color-primary-light-9: #f2f3f5;
  --el-color-primary-dark-2: #000000;
  --el-border-radius-base: 8px;
  --el-border-radius-small: 6px;
  --el-font-family: var(--video-font);
  --el-text-color-primary: #18191c;
  --el-text-color-regular: #3f434a;
  --el-text-color-secondary: #61666d;
  --el-border-color: #e8eaee;
  --el-border-color-light: #eef0f3;
  --el-fill-color-light: #fafbfc;
  --el-bg-color-page: #f4f5f7;
}

html, body, #app { min-height: 100%; }
body {
  margin: 0;
  background: var(--video-bg);
  color: var(--video-text);
  font-family: var(--video-font);
  font-size: 14px;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

/* Element Plus 主题统一（黑白青） */
.el-button {
  border-radius: 8px;
  font-weight: 500;
  transition: color .18s ease, background-color .18s ease, border-color .18s ease, box-shadow .18s ease, transform .18s ease;
}
.el-button.el-button--primary {
  --el-button-bg-color: var(--video-ink);
  --el-button-border-color: var(--video-ink);
  --el-button-hover-bg-color: var(--video-ink-hover);
  --el-button-hover-border-color: var(--video-ink-hover);
  --el-button-active-bg-color: #000000;
  --el-button-active-border-color: #000000;
}
.el-button.el-button--primary.is-link, .el-button.el-button--primary.is-text {
  --el-button-text-color: var(--video-ink);
  --el-button-hover-link-text-color: var(--video-ink-hover);
}
.el-input__wrapper, .el-select__wrapper, .el-textarea__inner {
  border-radius: 8px;
  transition: box-shadow .18s ease, background-color .18s ease;
}
.el-input__wrapper.is-focus, .el-select__wrapper.is-focused, .el-textarea__inner:focus {
  box-shadow: 0 0 0 1px var(--video-ink) inset, 0 0 0 3px rgba(22, 24, 35, .10);
}
.el-input__inner::placeholder, .el-textarea__inner::placeholder { color: #b8bcc4; }
.el-card {
  border-radius: var(--video-radius);
  border: 1px solid var(--video-border);
  box-shadow: var(--video-shadow);
}
.el-card__header { border-bottom: 1px solid #f0f1f4; font-weight: 600; }
.el-tag { border-radius: 5px; font-weight: 600; }
/* 广告标识统一用橙色，与视频内容区分 */
.el-tag.el-tag--danger {
  --el-tag-bg-color: #ff6a1a;
  --el-tag-border-color: #ff6a1a;
  --el-tag-text-color: #fff;
}
.el-tag.el-tag--warning {
  --el-tag-bg-color: var(--video-accent-soft);
  --el-tag-border-color: rgba(0, 184, 196, .28);
  --el-tag-text-color: var(--video-accent-dark);
}
.el-empty__description p { color: var(--video-text-3); }
.el-message { border-radius: 10px; box-shadow: var(--video-shadow); }
.el-loading-mask { border-radius: inherit; }

/* 登录/注册页隐藏滚动条，注册页禁止滚动 */
html:has(.login-page),
html:has(.register-page) { scrollbar-width: none; }
html:has(.login-page)::-webkit-scrollbar,
html:has(.register-page)::-webkit-scrollbar { display: none; }
html:has(.register-page) { overflow: hidden; }

@keyframes videoRise {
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
  background: var(--video-bg);
}
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  height: auto;
  padding: 0;
  border-bottom: 1px solid var(--video-border);
  background: rgba(255, 255, 255, .94);
  backdrop-filter: saturate(1.4) blur(10px);
  box-shadow: 0 2px 10px rgba(24, 25, 28, .04);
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
  text-decoration: none;
}
.logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, var(--video-ink) 0%, #3a4152 55%, var(--video-accent) 140%);
  box-shadow: 0 5px 14px -4px rgba(22, 24, 35, .45);
}
.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}
.brand-name {
  font-size: 19px;
  font-weight: 700;
  color: var(--video-text);
  letter-spacing: 1px;
}
.brand-sub {
  margin-top: 3px;
  color: var(--video-accent-dark);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 2.5px;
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
  color: #3f434a;
  font-size: 20px;
  font-weight: 600;
  text-decoration: none;
  transition: color .2s ease;
}
.nav a::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 10px;
  height: 3px;
  border-radius: 3px;
  background: linear-gradient(90deg, var(--video-ink), var(--video-accent));
  transform: scaleX(0);
  transform-origin: center;
  transition: transform .2s ease;
}
.nav a:hover { color: var(--video-ink); }
.nav a:hover::after,
.nav a.router-link-exact-active::after { transform: scaleX(1); }
.nav a.router-link-exact-active {
  color: var(--video-ink);
  font-weight: 700;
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
  border: 1px solid #eef0f3;
  border-radius: 999px;
  background: #f7f8fa;
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--video-ink), var(--video-accent));
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}
.who {
  max-width: 180px;
  overflow: hidden;
  color: #4b5058;
  font-size: 12px;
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
  box-shadow: 0 6px 14px -6px rgba(22, 24, 35, .45);
}
.login-btn.el-button:hover {
  transform: translateY(-1px);
  box-shadow: 0 8px 18px -6px rgba(22, 24, 35, .5);
}
.logout-btn.el-button {
  border-radius: 999px;
  border-color: var(--video-ink);
  color: var(--video-ink);
  background: #fff;
}
.logout-btn.el-button:hover,
.logout-btn.el-button:focus {
  border-color: var(--video-ink);
  color: var(--video-ink-hover);
  background: var(--video-ink-soft);
}
.main {
  flex: 1;
  padding: 0;
}
@media (max-width: 767px) {
  .header-inner { gap: 10px; padding: 0 12px; height: 56px; }
  .brand { gap: 8px; }
  .logo { width: 32px; height: 32px; border-radius: 9px; }
  .brand-name { font-size: 16px; letter-spacing: 0; }
  .brand-sub { display: none; }
  .nav a { height: 56px; padding: 0 8px; font-size: 17px; }
  .nav a::after { left: 8px; right: 8px; bottom: 8px; }
  .login-btn.el-button { height: 32px; padding: 0 16px; font-size: 13px; letter-spacing: 0; }
  .right { gap: 6px; }
  .who { max-width: 80px; }
  .avatar { width: 26px; height: 26px; font-size: 12px; }
}
@media (max-width: 560px) {
  .who { display: none; }
  .user-chip { padding: 3px; }
}
</style>
