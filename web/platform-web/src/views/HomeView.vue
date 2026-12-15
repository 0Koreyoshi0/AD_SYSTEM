<script setup lang="ts">
import { RouterLink } from 'vue-router'

const entries = [
  { to: '/audit', title: '广告审核', desc: '待审列表、素材预览、通过 / 驳回（理由必填）' },
  { to: '/members', title: '会员管理', desc: '各站点注册会员与绑定状态' },
  { to: '/interest', title: '兴趣档案', desc: '按全局 UID 查询标签权重，支持人工增删改' },
  { to: '/ads', title: '广告列表', desc: '按状态筛选，可强制下线' }
]
</script>

<template>
  <div class="pc-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">管理控制台</h1>
        <p class="page-sub">广告平台运营管理入口，选择要进入的管理模块</p>
      </div>
      <span class="head-badge">管理员</span>
    </div>
    <div class="cards">
      <div v-for="entry in entries" :key="entry.to" class="entry-card">
        <div class="entry-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"
               stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <rect x="4" y="4" width="7" height="7" rx="1.5" />
            <rect x="13" y="4" width="7" height="7" rx="1.5" />
            <rect x="4" y="13" width="7" height="7" rx="1.5" />
            <rect x="13" y="13" width="7" height="7" rx="1.5" />
          </svg>
        </div>
        <h3 class="entry-title">{{ entry.title }}</h3>
        <p class="desc">{{ entry.desc }}</p>
        <div class="entry-action">
          <RouterLink :to="entry.to"><el-button type="primary" plain>进入</el-button></RouterLink>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}
.entry-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 22px 22px 20px;
  background: #fff;
  border: 1px solid var(--pt-border);
  border-radius: var(--pt-radius);
  box-shadow: var(--pt-shadow);
  transition: transform .2s ease, box-shadow .2s ease, border-color .2s ease;
  animation: pcRise .22s ease both;
}
.entry-card:hover {
  transform: translateY(-2px);
  border-color: #c6d7ff;
  box-shadow: var(--pt-shadow-hover);
}
.entry-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  margin-bottom: 14px;
  border-radius: 10px;
  color: var(--pt-primary);
  background: var(--pt-primary-soft);
}
.entry-title {
  margin: 0 0 8px;
  color: var(--pt-text);
  font-size: 16px;
  font-weight: 700;
}
.desc {
  flex: 1;
  margin: 0 0 18px;
  min-height: 44px;
  color: var(--pt-text-3);
  font-size: 13px;
  line-height: 1.65;
}
.entry-action { display: flex; }
.entry-action .el-button { min-width: 84px; }
@media (max-width: 767px) {
  .cards { grid-template-columns: 1fr; }
  .entry-card { padding: 18px 16px; }
}
</style>
