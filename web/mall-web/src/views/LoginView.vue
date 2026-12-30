<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'
import { useAuth } from '../composables/useAuth'

interface LoginResponse {
  token: string
  userType: string
  uid: string
  degraded: boolean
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
const showPassword = ref(false)

async function submit(): Promise<void> {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const data = await request.post<LoginResponse>('/api/mall/login', {
      username: form.username,
      password: form.password
    })
    save(data.token, { mid: 0, role: data.userType, name: form.username, uid: data.uid })
    ElMessage.success(data.degraded ? '登录成功（平台暂不可达，未绑定全局身份）' : '登录成功')
    const bindBack = typeof route.query.bindBack === 'string' ? route.query.bindBack : ''
    if (bindBack) {
      // 从媒体站广告点进来：登录成功后先去媒体站完成「绑定」，再由它跳到广告商品页
      const target = new URL(bindBack)
      target.searchParams.set('uid', data.uid)
      window.location.href = target.toString()
      return
    }
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    void router.push(redirect)
  } catch (e) {
    ElMessage.error(e instanceof BizError ? e.message : '登录失败')
  } finally {
    loading.value = false
  }
}

/** 登录页如果是被广告点击 / 注册页带 redirect、bindBack 过来的，去注册时也要把参数传下去。 */
const registerLink = computed(() => {
  const query: Record<string, string> = {}
  for (const key of ['redirect', 'bindBack'] as const) {
    const value = route.query[key]
    if (typeof value === 'string' && value) {
      query[key] = value
    }
  }
  return Object.keys(query).length > 0 ? { name: 'register', query } : { name: 'register' }
})
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand-row">
        <span class="brand-mark" aria-hidden="true">优</span>
        <span class="brand-text">
          <span class="brand-name">优选商城</span>
          <span class="brand-sub">品质电商</span>
        </span>
      </div>
      <h2 class="login-title">商城登录</h2>
      <el-form label-position="top" class="login-form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="账号" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" size="large" placeholder="请输入密码" :type="showPassword ? 'text' : 'password'">
            <template #suffix>
              <button
                type="button"
                class="pwd-toggle"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <svg v-if="!showPassword" viewBox="0 0 24 24" width="18" height="18" fill="none"
                     stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
                  <circle cx="12" cy="12" r="2.8" />
                </svg>
                <svg v-else viewBox="0 0 24 24" width="18" height="18" fill="none"
                     stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M3 3l18 18" />
                  <path d="M10.6 5.7A10.9 10.9 0 0 1 12 5.5c6 0 9.5 6.5 9.5 6.5a17.6 17.6 0 0 1-3.4 4.1" />
                  <path d="M6.6 6.9A17.3 17.3 0 0 0 2.5 12s3.5 6.5 9.5 6.5a10.4 10.4 0 0 0 4.6-1.1" />
                  <path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" />
                </svg>
              </button>
            </template>
          </el-input>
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
    radial-gradient(880px 380px at 50% -12%, rgba(225, 37, 27, .07), transparent 62%),
    radial-gradient(640px 340px at 100% 110%, rgba(255, 103, 0, .05), transparent 60%),
    #f6f6f7;
}
.login-card {
  position: relative;
  width: 100%;
  max-width: 350px;
  padding: 36px 34px 32px;
  background: #fff;
  border: 1px solid #ececef;
  border-radius: 18px;
  box-shadow:
    0 1px 2px rgba(17, 24, 39, .04),
    0 24px 60px -24px rgba(17, 24, 39, .18);
  overflow: hidden;
  animation: cardIn .7s cubic-bezier(.16, 1, .3, 1) both;
}
.login-card::before {
  content: '';
  position: absolute;
  inset: 0;
  padding: 2px;
  border-radius: inherit;
  background: linear-gradient(135deg, #e1251b, #ff6700);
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
  background: linear-gradient(135deg, #e1251b, #ff6700);
  color: #fff;
  font-size: 20px;
  font-weight: 800;
  box-shadow: 0 6px 14px -6px rgba(225, 37, 27, .55);
}
.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}
.brand-name {
  color: var(--mall-text);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: .5px;
}
.brand-sub {
  margin-top: 3px;
  color: #9aa0aa;
  font-size: 11px;
  letter-spacing: 3px;
}
.login-title {
  margin: 30px 0 26px;
  color: var(--mall-text);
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
  background: #f7f7f8;
  box-shadow: 0 0 0 1px #e6e8eb inset;
  transition: background-color .18s ease, box-shadow .18s ease;
}
.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #d5d8dd inset;
}
.login-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--mall-red) inset, 0 0 0 4px rgba(225, 37, 27, .10);
}
.login-form :deep(.el-input__inner) { height: 44px; }
.pwd-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-right: -5px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: #9aa0aa;
  cursor: pointer;
  transition: color .18s ease, background-color .18s ease;
}
.pwd-toggle:hover {
  color: var(--mall-red);
  background: #fdeceb;
}
.pwd-toggle:focus-visible {
  outline: 2px solid rgba(225, 37, 27, .35);
  outline-offset: 1px;
}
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
  background: linear-gradient(135deg, #e63329, #d21f15);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: .4em;
  text-indent: .4em;
  box-shadow: 0 10px 22px -10px rgba(225, 37, 27, .65);
  transition: background .18s ease, box-shadow .18s ease, transform .18s ease;
}
.submit-btn.el-button::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(105deg, transparent 38%, rgba(255, 255, 255, .3) 50%, transparent 62%);
  transform: translateX(-130%);
  transition: transform .65s cubic-bezier(.22, 1, .36, 1);
  pointer-events: none;
}
.submit-btn.el-button:hover {
  background: linear-gradient(135deg, #f04036, #dd241a);
  box-shadow: 0 12px 26px -10px rgba(225, 37, 27, .72);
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
.register-link:hover { color: var(--mall-red); }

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
    padding: 24px 16px;
  }
  .login-card { padding: 30px 22px 28px; }
  .login-title { margin: 24px 0 22px; font-size: 22px; }
}
@media (prefers-reduced-motion: reduce) {
  .submit-btn.el-button { transition: none; }
}
</style>
