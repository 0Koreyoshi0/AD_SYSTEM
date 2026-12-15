<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'
import { useAuth } from '../composables/useAuth'

interface LoginResponse {
  token: string
  role: string
  memberId: number
  username: string
}

const route = useRoute()
const router = useRouter()
const { save } = useAuth()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

async function submit(): Promise<void> {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const data = await request.post<LoginResponse>('/api/auth/login', { ...form })
    save(data.token, { mid: data.memberId, role: data.role, name: data.username, uid: '' })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    void router.push(redirect)
  } catch (e) {
    ElMessage.error(e instanceof BizError ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-row">
        <span class="brand-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor"
               stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="4" width="18" height="14" rx="3" />
            <path d="M8 21h8M12 18v3M7.5 9.5h9M7.5 13h5.5" />
          </svg>
        </span>
        <span class="brand-text">
          <span class="brand-name">广告平台</span>
          <span class="brand-sub">AD PLATFORM</span>
        </span>
      </div>
      <h2 class="login-title">平台登录</h2>
      <p class="login-desc">使用您的平台账号登录控制台</p>
      <el-form label-position="top" class="login-form" @submit.prevent>
        <el-form-item label="账号">
          <el-input v-model="form.username" size="large" placeholder="账号" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" size="large" type="password" show-password placeholder="请输入密码" />
        </el-form-item>
        <el-form-item class="submit-item">
          <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submit">登录</el-button>
        </el-form-item>
      </el-form>
      <p class="login-foot">广告平台控制台 · 安全登录</p>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  min-height: 100vh;
  padding: 48px 20px;
  background:
    radial-gradient(880px 380px at 50% -12%, rgba(51, 112, 255, .10), transparent 62%),
    radial-gradient(640px 340px at 100% 110%, rgba(51, 112, 255, .06), transparent 60%),
    #f4f6fa;
}
.login-card {
  position: relative;
  width: 100%;
  max-width: 380px;
  padding: 38px 36px 30px;
  background: #fff;
  border: 1px solid #e7eaf1;
  border-radius: 18px;
  box-shadow:
    0 1px 2px rgba(17, 24, 39, .04),
    0 24px 60px -28px rgba(23, 43, 99, .22);
  animation: loginCardIn .6s cubic-bezier(.16, 1, .3, 1) both;
}
.brand-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  flex-shrink: 0;
  color: #fff;
  background: linear-gradient(135deg, #3370ff, #1f57e0);
  box-shadow: 0 6px 14px -6px rgba(51, 112, 255, .6);
}
.brand-text { display: flex; flex-direction: column; line-height: 1.15; }
.brand-name {
  color: var(--pt-text);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: .5px;
}
.brand-sub {
  margin-top: 3px;
  color: #9aa2b1;
  font-size: 10px;
  letter-spacing: 2.5px;
}
.login-title {
  margin: 28px 0 6px;
  color: var(--pt-text);
  font-size: 24px;
  font-weight: 700;
  letter-spacing: .5px;
}
.login-desc {
  margin: 0 0 24px;
  color: var(--pt-text-3);
  font-size: 13px;
}
.login-form :deep(.el-form-item) { margin-bottom: 18px; }
.login-form :deep(.el-form-item__label) {
  padding-bottom: 6px;
  color: var(--pt-text-2);
  font-size: 13px;
  font-weight: 500;
  line-height: 1.3;
}
.login-form :deep(.el-input__wrapper) {
  padding: 1px 14px;
  border-radius: 10px;
  background: #f7f8fb;
  box-shadow: 0 0 0 1px #e4e7ee inset;
  transition: background-color .18s ease, box-shadow .18s ease;
}
.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #cfd6e4 inset;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--pt-primary) inset, 0 0 0 4px rgba(51, 112, 255, .12);
}
.login-form :deep(.el-input__inner) { height: 44px; }
.submit-item { margin-top: 26px; margin-bottom: 0 !important; }
.submit-item :deep(.el-form-item__content) { width: 100%; }
.submit-btn.el-button {
  width: 100%;
  height: 46px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #3f7bff, #2a63ea);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: .3em;
  text-indent: .3em;
  box-shadow: 0 10px 22px -10px rgba(51, 112, 255, .7);
  transition: background .18s ease, box-shadow .18s ease, transform .18s ease;
}
.submit-btn.el-button:hover {
  background: linear-gradient(135deg, #4f88ff, #316cef);
  box-shadow: 0 12px 26px -10px rgba(51, 112, 255, .78);
  transform: translateY(-1px);
}
.submit-btn.el-button:active { transform: translateY(0) scale(.99); }
.login-foot {
  margin: 22px 0 0;
  color: #a2a9b6;
  font-size: 12px;
  text-align: center;
  letter-spacing: .5px;
}
@keyframes loginCardIn {
  from { opacity: 0; transform: translateY(16px) scale(.98); }
  to { opacity: 1; transform: none; }
}
@media (max-width: 767px) {
  .login-page { align-items: flex-start; padding: 28px 16px; }
  .login-card { padding: 30px 22px 26px; }
  .login-title { margin-top: 22px; font-size: 22px; }
}
</style>
