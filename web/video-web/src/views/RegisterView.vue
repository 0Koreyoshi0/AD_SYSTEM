<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'

interface RegisterResponse {
  token: string
  uid: string
}

const route = useRoute()
const form = reactive({ username: '', nickname: '', password: '', confirm: '' })
const loading = ref(false)
const router = useRouter()

/**
 * 注册成功只提示、不自动登录：注册接口虽然返回 token，但注册后要让用户
 * 重新登录一次，登录成功后再按 redirect 回到原来要去的地方
 * （例如从广告点击过来的绑定页 / 商品详情）。
 */
async function submit(): Promise<void> {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  if (form.password !== form.confirm) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  if (loading.value) {
    return
  }
  loading.value = true
  try {
    await request.post<RegisterResponse>('/api/viewer/register', {
      username: form.username,
      password: form.password,
      nickname: form.nickname
    })
    ElMessage.success('注册成功，请登录')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    if (redirect) {
      void router.push({ name: 'login', query: { redirect, username: form.username } })
    } else {
      void router.push({ name: 'login', query: { username: form.username } })
    }
  } catch (e) {
    ElMessage.error(e instanceof BizError ? e.message : '注册失败')
  } finally {
    loading.value = false
  }
}

/**
 * 从广告点击过来的注册地址上可能带着 redirect（绑定页 / 商品详情），
 * 返回登录时把 redirect 与账号一起带过去，登录后就能回到广告对应的位置。
 */
const loginLink = computed(() => {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  return redirect
    ? { name: 'login', query: { redirect, username: form.username } }
    : { name: 'login', query: form.username ? { username: form.username } : {} }
})
</script>

<template>
  <div class="register-page">
    <div class="register-card">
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
      <h2 class="register-title">注册账号</h2>
      <el-form label-position="top" class="register-form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="账号" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.nickname" size="large" placeholder="昵称" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" size="large" type="password" placeholder="密码" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.confirm" size="large" type="password" placeholder="确认密码" />
        </el-form-item>
        <el-form-item class="submit-item">
          <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submit">注册</el-button>
        </el-form-item>
      </el-form>
      <div class="back-row">
        <RouterLink class="back-link" :to="loginLink">已有账号？返回登录</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.register-page {
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  min-height: calc(100vh - 65px);
  padding: 32px 20px;
  background:
    radial-gradient(880px 380px at 50% -12%, rgba(0, 184, 196, .10), transparent 62%),
    radial-gradient(640px 340px at 100% 110%, rgba(66, 99, 255, .07), transparent 60%),
    #f5f6f8;
}
.register-card {
  position: relative;
  width: 100%;
  max-width: 370px;
  padding: 32px 32px 26px;
  background: #fff;
  border: 1px solid #eceef1;
  border-radius: 18px;
  box-shadow:
    0 1px 2px rgba(24, 25, 28, .04),
    0 24px 60px -24px rgba(24, 25, 28, .18);
  overflow: hidden;
  animation: cardIn .7s cubic-bezier(.16, 1, .3, 1) both;
}
.register-card::before {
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
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: linear-gradient(135deg, var(--video-ink), var(--video-accent));
  box-shadow: 0 6px 14px -6px rgba(22, 24, 35, .45);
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
  font-weight: 700;
  letter-spacing: 2px;
}
.register-title {
  margin: 20px 0 20px;
  color: var(--video-text);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: .5px;
}
.register-form :deep(.el-form-item) {
  margin-bottom: 14px;
  animation: fieldIn .42s cubic-bezier(.16, 1, .3, 1) both;
}
.register-form :deep(.el-form-item:nth-child(1)) { animation-delay: .02s; }
.register-form :deep(.el-form-item:nth-child(2)) { animation-delay: .06s; }
.register-form :deep(.el-form-item:nth-child(3)) { animation-delay: .1s; }
.register-form :deep(.el-form-item:nth-child(4)) { animation-delay: .14s; }
.register-form :deep(.el-form-item:nth-child(5)) { animation-delay: .18s; }
.register-form :deep(.el-input__wrapper) {
  padding: 1px 14px;
  border-radius: 10px;
  background: #f7f8fa;
  box-shadow: 0 0 0 1px #e6e9ed inset;
  transition: background-color .18s ease, box-shadow .18s ease;
}
.register-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #d5d9df inset;
}
.register-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--video-ink) inset, 0 0 0 4px rgba(22, 24, 35, .10);
}
.register-form :deep(.el-input__inner) { height: 44px; }
.submit-item {
  margin-top: 18px;
  margin-bottom: 0;
}
.submit-item :deep(.el-form-item__content) { width: 100%; }
.submit-btn.el-button {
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
.submit-btn.el-button:hover {
  background: linear-gradient(135deg, #424858, #23262f);
  box-shadow: 0 12px 26px -10px rgba(22, 24, 35, .55);
  transform: translateY(-1px);
}
.submit-btn.el-button:active { transform: translateY(0) scale(.99); }
.back-row {
  margin-top: 14px;
  text-align: right;
}
.back-link {
  color: #8a909a;
  font-size: 13px;
  text-decoration: none;
  transition: color .18s ease;
}
.back-link:hover { color: var(--video-ink); }
@keyframes cardIn {
  from { opacity: 0; transform: translateY(20px) scale(.98); }
  to { opacity: 1; transform: none; }
}
@keyframes fieldIn {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: none; }
}
@media (max-width: 767px) {
  .register-page {
    align-items: flex-start;
    padding: 20px 16px;
  }
  .register-card { padding: 26px 22px 22px; }
  .register-title { margin: 18px 0 16px; font-size: 21px; }
}
@media (prefers-reduced-motion: reduce) {
  .register-card { animation: none; }
}
</style>
