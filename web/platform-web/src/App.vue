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
  <div class="layout">
    <input id="pt-nav-toggle" class="nav-toggle" type="checkbox" aria-hidden="true" />

    <aside class="sidebar">
      <div class="brand">
        <span class="brand-logo" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"
               stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="4" width="18" height="14" rx="3" />
            <path d="M8 21h8M12 18v3M7.5 9.5h9M7.5 13h5.5" />
          </svg>
        </span>
        <span class="brand-text">
          <span class="brand-title">广告平台 · {{ isAdmin ? '管理端' : isAdvertiser ? '广告主工作台' : isPublisher ? '媒体工作台' : '控制台' }}</span>
        </span>
      </div>

      <nav class="nav">
        <template v-if="isAdmin">
          <RouterLink to="/">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 10.5 12 3l9 7.5" /><path d="M5 9.5V20h14V9.5" /></svg>
            <span>首页</span>
          </RouterLink>
          <RouterLink to="/audit">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3 4 6v6c0 4.5 3.4 7.7 8 9 4.6-1.3 8-4.5 8-9V6l-8-3Z" /><path d="m9 12 2 2 4-4" /></svg>
            <span>广告审核</span>
          </RouterLink>
          <RouterLink to="/members">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="9" cy="8" r="3.2" /><path d="M3.5 20c.5-3.4 2.7-5.2 5.5-5.2s5 1.8 5.5 5.2" /><path d="M16 5.2a3 3 0 0 1 0 5.6M17.5 14.5c1.7.6 2.8 2.4 3 5.5" /></svg>
            <span>会员</span>
          </RouterLink>
          <RouterLink to="/interest">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h10" /><circle cx="8" cy="7" r="1.6" /><circle cx="15" cy="12" r="1.6" /></svg>
            <span>兴趣档案</span>
          </RouterLink>
          <RouterLink to="/ads">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3" /><path d="M7 9h10M7 13h10M7 17h6" /></svg>
            <span>广告列表</span>
          </RouterLink>
        </template>
        <template v-else-if="isAdvertiser">
          <RouterLink to="/advertiser/ads">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3" /><path d="M7 9h10M7 13h10M7 17h6" /></svg>
            <span>我的广告</span>
          </RouterLink>
          <RouterLink to="/advertiser/placement">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h16" /><circle cx="9" cy="6" r="2" /><circle cx="15" cy="12" r="2" /><circle cx="8" cy="18" r="2" /></svg>
            <span>投放配置</span>
          </RouterLink>
          <RouterLink to="/advertiser/stat">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></svg>
            <span>我的数据</span>
          </RouterLink>
        </template>
        <template v-else-if="isPublisher">
          <RouterLink to="/publisher/slots">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3" /><path d="M3 10h18M10 10v10" /></svg>
            <span>我的广告位</span>
          </RouterLink>
          <RouterLink to="/publisher/stat">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></svg>
            <span>我的数据</span>
          </RouterLink>
          <RouterLink to="/publisher/settlement">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 3h12v18l-3-2-3 2-3-2-3 2V3Z" /><path d="M9 8h6M9 12h6M9 16h3" /></svg>
            <span>结算单</span>
          </RouterLink>
        </template>
      </nav>

      <div class="sidebar-foot">
        <span class="dot"></span>
        <span>广告平台控制台</span>
      </div>
    </aside>

    <div class="topbar">
      <label for="pt-nav-toggle" class="menu-btn" aria-label="切换导航">
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" /></svg>
      </label>
      <div class="topbar-title">
        <span class="crumb-muted">工作台</span>
        <span class="crumb-sep">/</span>
        <span class="crumb-current">广告平台 · {{ isAdmin ? '管理端' : isAdvertiser ? '广告主工作台' : isPublisher ? '媒体工作台' : '控制台' }}</span>
      </div>
      <div class="right">
        <template v-if="isLoggedIn">
          <span class="user-chip">
            <span class="avatar" aria-hidden="true">{{ (user?.name || '广').slice(0, 1) }}</span>
            <span class="who">{{ user?.name }}（{{ user?.role }}）</span>
          </span>
          <el-button class="logout-btn" size="small" @click="signOut">退出</el-button>
        </template>
        <RouterLink v-else to="/login"><el-button size="small" type="primary">登录</el-button></RouterLink>
      </div>
    </div>

    <label for="pt-nav-toggle" class="nav-mask" aria-hidden="true"></label>

    <main class="main">
      <RouterView />
    </main>
  </div>
</template>

<style>
html:root {
  --pt-primary: #3370ff;
  --pt-primary-dark: #245bdb;
  --pt-primary-soft: #eef3ff;
  --pt-bg: #f4f6fa;
  --pt-sidebar: #ffffff;
  --pt-text: #1d2129;
  --pt-text-2: #4e5969;
  --pt-text-3: #86909c;
  --pt-border: #e5e8ef;
  --pt-border-light: #eef0f5;
  --pt-radius: 12px;
  --pt-shadow: 0 1px 3px rgba(16, 24, 40, .04), 0 6px 18px rgba(16, 24, 40, .04);
  --pt-shadow-hover: 0 10px 28px rgba(16, 24, 40, .10);
  --pt-font: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", "Helvetica Neue", Arial, sans-serif;

  --el-color-primary: #3370ff;
  --el-color-primary-light-3: #6194ff;
  --el-color-primary-light-5: #90b3ff;
  --el-color-primary-light-7: #bfd2ff;
  --el-color-primary-light-8: #d6e1ff;
  --el-color-primary-light-9: #eef3ff;
  --el-color-primary-dark-2: #245bdb;
  --el-border-radius-base: 8px;
  --el-border-radius-small: 6px;
  --el-font-family: var(--pt-font);
  --el-text-color-primary: #1d2129;
  --el-text-color-regular: #4e5969;
  --el-text-color-secondary: #86909c;
  --el-border-color: #dfe3ec;
  --el-border-color-light: #eef0f5;
  --el-fill-color-light: #f7f8fa;
  --el-bg-color-page: #f4f6fa;
}

html, body, #app { min-height: 100%; }
body {
  margin: 0;
  background: var(--pt-bg);
  color: var(--pt-text);
  font-family: var(--pt-font);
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
  --el-button-bg-color: var(--pt-primary);
  --el-button-border-color: var(--pt-primary);
  --el-button-hover-bg-color: #4c84ff;
  --el-button-hover-border-color: #4c84ff;
  --el-button-active-bg-color: var(--pt-primary-dark);
  --el-button-active-border-color: var(--pt-primary-dark);
}
.el-button.el-button--primary.is-plain {
  --el-button-bg-color: var(--pt-primary-soft);
  --el-button-border-color: #bcd0ff;
  --el-button-text-color: var(--pt-primary);
  --el-button-hover-bg-color: var(--pt-primary);
  --el-button-hover-border-color: var(--pt-primary);
  --el-button-hover-text-color: #fff;
}
.el-input__wrapper, .el-select__wrapper, .el-textarea__inner {
  border-radius: 8px;
  transition: box-shadow .18s ease;
}
.el-input__wrapper.is-focus, .el-select__wrapper.is-focused, .el-textarea__inner:focus {
  box-shadow: 0 0 0 1px var(--pt-primary) inset, 0 0 0 3px rgba(51, 112, 255, .12);
}
.el-input__inner::placeholder, .el-textarea__inner::placeholder { color: #b6bdc9; }
.el-card {
  border-radius: var(--pt-radius);
  border: 1px solid var(--pt-border);
  box-shadow: var(--pt-shadow);
  background: #fff;
}
.el-card__header { border-bottom: 1px solid var(--pt-border-light); font-weight: 600; color: var(--pt-text); }
.el-table {
  --el-table-header-bg-color: #f7f8fb;
  --el-table-header-text-color: #4e5969;
  --el-table-row-hover-bg-color: #f4f7ff;
  --el-table-border-color: #eef0f5;
  --el-table-text-color: #333b48;
  border-radius: 10px;
  font-size: 13px;
}
.el-table th.el-table__cell { font-weight: 600; background: #f7f8fb; }
.el-table .el-table__cell { padding: 10px 0; }
.el-dialog {
  border-radius: 14px;
  overflow: hidden;
  max-width: calc(100vw - 32px);
}
.el-dialog__header { margin-right: 0; padding: 20px 24px 12px; border-bottom: 1px solid var(--pt-border-light); }
.el-dialog__title { font-weight: 600; color: var(--pt-text); }
.el-dialog__body { padding: 20px 24px; }
.el-dialog__footer { padding: 12px 24px 20px; }
.el-alert { border-radius: 10px; padding: 12px 16px; align-items: flex-start; }
.el-message { border-radius: 10px; box-shadow: var(--pt-shadow); }
.el-pagination .el-pager li { border-radius: 6px; }
.el-pagination.is-background .el-pager li.is-active { background: var(--pt-primary); }
.el-tag { border-radius: 6px; }
.el-divider__text { color: var(--pt-text-2); font-weight: 600; background: #fff; }
.el-loading-mask { border-radius: inherit; }
.el-statistic__head { color: var(--pt-text-3); font-size: 13px; margin-bottom: 6px; }
.el-statistic__content { font-family: var(--pt-font); font-variant-numeric: tabular-nums; font-weight: 700; }

/* 统一页面骨架 */
.pc-page { max-width: 1440px; margin: 0 auto; padding: 24px 28px 48px; }
.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}
.page-title {
  margin: 0;
  font-size: 22px;
  line-height: 1.35;
  font-weight: 700;
  color: var(--pt-text);
  letter-spacing: .2px;
}
.page-sub { margin: 6px 0 0; color: var(--pt-text-3); font-size: 13px; line-height: 1.5; }
.page-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.head-badge {
  display: inline-flex;
  align-items: center;
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--pt-primary-soft);
  color: var(--pt-primary);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: .3px;
}
.panel-card { animation: pcRise .22s ease both; }
.panel-card .el-card__body { padding: 20px 22px 22px; }
.table-card { overflow: hidden; animation: pcRise .22s ease both; }
.table-card .el-card__body { padding: 16px 20px 20px; }
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--pt-text);
}
.section-title::before {
  content: '';
  width: 4px;
  height: 15px;
  border-radius: 2px;
  background: var(--pt-primary);
}
.filters { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.filters .el-date-editor { max-width: 100%; }

/* KPI 卡 */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
.kpi-card {
  position: relative;
  overflow: hidden;
  padding: 18px 20px 16px;
  background: #fff;
  border: 1px solid var(--pt-border);
  border-radius: var(--pt-radius);
  box-shadow: var(--pt-shadow);
  transition: transform .2s ease, box-shadow .2s ease;
  animation: pcRise .24s ease both;
}
.kpi-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  background: linear-gradient(90deg, var(--pt-primary), #69a0ff);
}
.kpi-card:hover { transform: translateY(-2px); box-shadow: var(--pt-shadow-hover); }
.kpi-label { color: var(--pt-text-3); font-size: 13px; margin-bottom: 8px; }
.kpi-value {
  color: var(--pt-text);
  font-size: 26px;
  line-height: 1.2;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  word-break: break-all;
}
.kpi-note { margin-top: 6px; color: var(--pt-text-3); font-size: 12px; }
.muted { color: var(--pt-text-3); font-size: 12px; }

/* 登录页隐藏控制台外壳 */
body:has(.login-page) .sidebar,
body:has(.login-page) .topbar,
body:has(.login-page) .menu-btn,
body:has(.login-page) .nav-mask { display: none; }
body:has(.login-page) .main { padding: 0; }

@keyframes pcRise {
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
@media (max-width: 1200px) {
  .pc-page { padding: 20px 20px 40px; }
}
@media (max-width: 767px) {
  .pc-page { padding: 16px 14px 36px; }
  .page-title { font-size: 19px; }
  .panel-card .el-card__body { padding: 16px 14px 18px; }
  .table-card .el-card__body { padding: 12px 10px 16px; }
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .kpi-card { padding: 14px 14px 12px; }
  .kpi-value { font-size: 20px; }
  .filters { width: 100%; }
  .filters .el-select, .filters .el-date-editor { flex: 1 1 140px; width: 100% !important; }
  .filters .el-button { flex: 0 0 auto; }
}
@media (max-width: 480px) {
  .kpi-grid { grid-template-columns: 1fr; }
}
</style>

<style scoped>
.layout { min-height: 100vh; background: var(--pt-bg); }
.nav-toggle { position: fixed; width: 1px; height: 1px; opacity: 0; pointer-events: none; }

.sidebar {
  position: fixed;
  top: 0;
  left: 0;
  bottom: 0;
  z-index: 60;
  display: flex;
  flex-direction: column;
  width: 216px;
  background: var(--pt-sidebar);
  border-right: 1px solid var(--pt-border);
  transition: transform .22s ease;
}
.brand {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 56px;
  padding: 0 14px;
  border-bottom: 1px solid var(--pt-border-light);
  flex-shrink: 0;
}
.brand-logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 9px;
  flex-shrink: 0;
  color: #fff;
  background: linear-gradient(135deg, #3370ff, #1f57e0);
  box-shadow: 0 4px 10px -4px rgba(51, 112, 255, .65);
}
.brand-text { display: flex; min-width: 0; }
.brand-title {
  color: var(--pt-text);
  font-size: 12px;
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: 0;
}
.nav {
  flex: 1;
  overflow-y: auto;
  padding: 12px 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.nav a {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 40px;
  padding: 0 12px;
  border-radius: 8px;
  color: var(--pt-text-2);
  font-size: 13px;
  font-weight: 500;
  text-decoration: none;
  transition: color .16s ease, background-color .16s ease;
}
.nav a svg { flex-shrink: 0; color: #8a93a3; transition: color .16s ease; }
.nav a:hover { color: var(--pt-primary); background: #f3f6fd; }
.nav a:hover svg { color: var(--pt-primary); }
.nav a.router-link-exact-active {
  color: var(--pt-primary);
  font-weight: 600;
  background: var(--pt-primary-soft);
}
.nav a.router-link-exact-active svg { color: var(--pt-primary); }
.nav a.router-link-exact-active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 10px;
  bottom: 10px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--pt-primary);
}
.sidebar-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 18px;
  border-top: 1px solid var(--pt-border-light);
  color: var(--pt-text-3);
  font-size: 12px;
  flex-shrink: 0;
}
.dot { width: 6px; height: 6px; border-radius: 50%; background: #23c343; }

.topbar {
  position: fixed;
  top: 0;
  left: 216px;
  right: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 56px;
  padding: 0 24px;
  background: rgba(255, 255, 255, .96);
  border-bottom: 1px solid var(--pt-border);
  backdrop-filter: blur(8px);
  box-sizing: border-box;
}
.menu-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 8px;
  color: var(--pt-text-2);
  cursor: pointer;
  transition: background-color .16s ease, color .16s ease;
}
.menu-btn:hover { background: #f1f4f9; color: var(--pt-primary); }
.topbar-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
  font-size: 13px;
}
.crumb-muted { color: var(--pt-text-3); flex-shrink: 0; }
.crumb-sep { color: #c9cfda; flex-shrink: 0; }
.crumb-current {
  color: var(--pt-text);
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.right { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 10px 3px 3px;
  border: 1px solid var(--pt-border-light);
  border-radius: 999px;
  background: #f7f8fb;
}
.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  flex-shrink: 0;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  background: linear-gradient(135deg, #3370ff, #1f57e0);
}
.who {
  max-width: 200px;
  overflow: hidden;
  color: var(--pt-text-2);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.logout-btn.el-button {
  border-radius: 999px;
  color: var(--pt-text-2);
  border-color: var(--pt-border);
  background: #fff;
}
.logout-btn.el-button:hover,
.logout-btn.el-button:focus {
  color: var(--pt-primary);
  border-color: #a9c2ff;
  background: var(--pt-primary-soft);
}
.nav-mask {
  position: fixed;
  inset: 0;
  z-index: 55;
  background: rgba(15, 23, 42, .32);
  opacity: 0;
  visibility: hidden;
  transition: opacity .2s ease, visibility .2s ease;
}
.main {
  min-height: 100vh;
  padding: 56px 0 0 216px;
  box-sizing: border-box;
}

@media (max-width: 1200px) {
  .sidebar { transform: translateX(-100%); width: 216px; box-shadow: 8px 0 24px rgba(15, 23, 42, .12); }
  .nav-toggle:checked ~ .sidebar { transform: translateX(0); }
  .nav-toggle:checked ~ .nav-mask { opacity: 1; visibility: visible; }
  .topbar { left: 0; padding: 0 16px; }
  .menu-btn { display: inline-flex; }
  .main { padding: 56px 0 0; }
}
@media (max-width: 767px) {
  .sidebar { width: min(240px, 82vw); }
  .topbar { gap: 8px; padding: 0 12px; }
  .crumb-muted, .crumb-sep { display: none; }
  .who { max-width: 96px; }
}
@media (max-width: 480px) {
  .who { display: none; }
  .user-chip { padding: 3px; }
}
</style>
