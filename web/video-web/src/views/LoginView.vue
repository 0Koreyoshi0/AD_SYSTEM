<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'
import { useAuth } from '../composables/useAuth'

interface LoginResponse {
  token: string
  uid: string
  boundUid?: string
}

const route = useRoute()
const router = useRouter()
const { save } = useAuth()
const loading = ref(false)
// 从注册页跳过来时会把刚注册的账号带在 username 参数里，这里直接填上，用户只需输密码
const form = reactive({
  username: typeof route.query.username === 'string' ? route.query.username : '',
  password: ''
})

async function submit(): Promise<void> {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const data = await request.post<LoginResponse>('/api/viewer/login', { ...form })
    save(data.token, { mid: 0, role: 'VIEWER', name: form.username, uid: data.uid, boundUid: data.boundUid ?? '' })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    void router.push(redirect)
  } catch (e) {
    ElMessage.error(e instanceof BizError ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}

/** 登录页如果是被广告点击 / 注册页带 redirect 过来的，去注册时也要把 redirect 传下去。 */
const registerLink = computed(() => {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  return redirect ? { name: 'register', query: { redirect } } : { name: 'register' }
})
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-row">
        <span class="brand-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none">
            <rect x="2.5" y="4.5" width="19" height="15" rx="4" fill="rgba(255,255,255,.2)" />
            <path d="M10 9.2v5.6l5-2.8-5-2.8Z" fill="#fff" />
          </svg>
        </span>
        <span class="brand-text">
          <span class="brand-name">闪影视频</span>
          <span class="brand-sub">VIDEO</span>
        </span>
      </div>
      <h2 class="login-title">观众登录</h2>
      <el-form class="login-form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="账号" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" size="large" placeholder="请输入密码" type="password" show-password />
        </el-form-item>
        <el-form-item class="submit-item">
          <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submit">登录</el-button>
        </el-form-item>
      </el-form>
      <div class="register-row">
        <RouterLink class="register-link" :to="registerLink">注册账号</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  min-height: calc(100vh - 65px);
  padding: 48px 20px;
  background:
    radial-gradient(880px 380px at 50% -12%, rgba(0, 184, 196, .10), transparent 62%),
    radial-gradient(640px 340px at 100% 110%, rgba(66, 99, 255, .07), transparent 60%),
    #f5f6f8;
}
.login-card {
  position: relative;
  width: 100%;
  max-width: 356px;
  padding: 36px 34px 34px;
  background: #fff;
  border: 1px solid #eceef1;
  border-radius: 18px;
  box-shadow:
    0 1px 2px rgba(24, 25, 28, .04),
    0 24px 60px -24px rgba(24, 25, 28, .18);
  overflow: hidden;
  animation: cardIn .7s cubic-bezier(.16, 1, .3, 1) both;
}
.login-card::before {
  content: '';
  position: absolute;
  inset: 0;
  padding: 2px;
  border-radius: inherit;
  background: linear-gradient(135deg, var(--video-ink), var(--video-accent));
  -webkit-mask: linear-gradient(#000 0 0) content-box, linear-gradient(#000 0 0);
  -webkit-mask-composite: xor;
  mask: linear-gradient(#000 0 0) content-box, linear-gradient(#000 0 0);
  mask-composite: exclude;
  pointer-events: none;
  animation: ringIn .8s .15s ease both;
}
.brand-row {
  display: flex;
  align-items: center;
  gap: 12px;
  animation: riseIn .55s .06s cubic-bezier(.16, 1, .3, 1) both;
}
.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: linear-gradient(135deg, var(--video-ink) 0%, #3a4152 55%, var(--video-accent) 140%);
  box-shadow: 0 6px 14px -6px rgba(22, 24, 35, .5);
}
.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}
.brand-name {
  color: var(--video-text);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: .5px;
}
.brand-sub {
  margin-top: 3px;
  color: var(--video-accent-dark);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 3px;
}
.login-title {
  margin: 30px 0 26px;
  color: var(--video-text);
  font-size: 24px;
  font-weight: 700;
  letter-spacing: .5px;
  animation: riseIn .55s .12s cubic-bezier(.16, 1, .3, 1) both;
}
.login-form :deep(.el-form-item) {
  margin-bottom: 18px;
  animation: riseIn .55s cubic-bezier(.16, 1, .3, 1) both;
}
.login-form :deep(.el-form-item:nth-child(1)) { animation-delay: .18s; }
.login-form :deep(.el-form-item:nth-child(2)) { animation-delay: .24s; }
.login-form :deep(.el-form-item:nth-child(3)) { animation-delay: .3s; }
.login-form :deep(.el-input__wrapper) {
  padding: 1px 14px;
  border-radius: 10px;
  background: #f7f8fa;
  box-shadow: 0 0 0 1px #e6e8ec inset;
  transition: background-color .18s ease, box-shadow .18s ease;
}
.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #d6d9df inset;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--video-ink) inset, 0 0 0 4px rgba(22, 24, 35, .10);
}
.login-form :deep(.el-input__inner) { height: 44px; }
.login-form :deep(.el-input__password) { color: #9aa0aa; }
.submit-item {
  margin-top: 26px;
  margin-bottom: 0;
}
.submit-item :deep(.el-form-item__content) { width: 100%; }
.submit-btn.el-button {
  position: relative;
  overflow: hidden;
  width: 100%;
  height: 46px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #333744, #161823);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: .4em;
  text-indent: .4em;
  box-shadow: 0 10px 22px -10px rgba(22, 24, 35, .45);
  transition: background .18s ease, box-shadow .18s ease, transform .18s ease;
}
.submit-btn.el-button::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(105deg, transparent 38%, rgba(255, 255, 255, .32) 50%, transparent 62%);
  transform: translateX(-130%);
  transition: transform .65s cubic-bezier(.22, 1, .36, 1);
  pointer-events: none;
}
.submit-btn.el-button:hover {
  background: linear-gradient(135deg, #424858, #23262f);
  box-shadow: 0 12px 26px -10px rgba(22, 24, 35, .55);
  transform: translateY(-1px);
}
.submit-btn.el-button:hover::after { transform: translateX(130%); }
.submit-btn.el-button:active { transform: translateY(0) scale(.99); }
.register-row {
  margin-top: 14px;
  text-align: right;
}
.register-link {
  color: #8a909a;
  font-size: 13px;
  text-decoration: none;
  transition: color .18s ease;
}
.register-link:hover { color: var(--video-ink); }

@keyframes cardIn {
  from { opacity: 0; transform: translateY(20px) scale(.98); }
  to { opacity: 1; transform: none; }
}
@keyframes ringIn {
  from { opacity: 0; }
  to { opacity: 1; }
}
@keyframes riseIn {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
@media (max-width: 767px) {
  .login-page {
    align-items: flex-start;
    min-height: calc(100vh - 57px);
    padding: 24px 16px;
  }
  .login-card { padding: 30px 22px 28px; }
  .login-title { margin: 24px 0 22px; font-size: 22px; }
}
@media (prefers-reduced-motion: reduce) {
  .submit-btn.el-button { transition: none; }
}
</style>
