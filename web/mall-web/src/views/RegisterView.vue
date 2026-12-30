<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'

interface RegisterResponse {
  token: string
  userType: string
  uid: string
  degraded: boolean
}

const route = useRoute()
const accountType = ref<'MERCHANT' | 'CONSUMER'>('MERCHANT')
const form = reactive({ username: '', shopName: '', nickname: '', password: '', confirm: '' })
const loading = ref(false)
const router = useRouter()

/**
 * 注册成功只提示、不自动登录：注册接口虽然返回 token，但注册后要让用户
 * 重新登录一次，登录成功后再按 redirect / bindBack 回到原来要去的地方
 * （例如从媒体站广告点击过来的绑定页 / 商品详情）。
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
    await request.post<RegisterResponse>('/api/mall/register', {
      username: form.username,
      password: form.password,
      userType: accountType.value,
      shopName: form.shopName,
      nickname: form.nickname
    })
    ElMessage.success('注册成功，请登录')
    const query: Record<string, string> = { username: form.username }
    for (const key of ['redirect', 'bindBack'] as const) {
      const value = route.query[key]
      if (typeof value === 'string' && value) {
        query[key] = value
      }
    }
    void router.push({ name: 'login', query })
  } catch (e) {
    ElMessage.error(e instanceof BizError ? e.message : '注册失败')
  } finally {
    loading.value = false
  }
}

/**
 * 从广告点击过来的注册地址上可能带着 redirect / bindBack，
 * 返回登录时把参数与账号一起带过去，登录后就能回到广告对应的位置。
 */
const loginLink = computed(() => {
  const query: Record<string, string> = {}
  if (form.username) {
    query.username = form.username
  }
  for (const key of ['redirect', 'bindBack'] as const) {
    const value = route.query[key]
    if (typeof value === 'string' && value) {
      query[key] = value
    }
  }
  return Object.keys(query).length > 0 ? { name: 'login', query } : { name: 'login' }
})
</script>

<template>
  <div class="register-page">
    <div class="register-card">
      <div class="brand-row">
        <span class="brand-mark" aria-hidden="true">优</span>
        <span class="brand-text">
          <span class="brand-name">优选商城</span>
          <span class="brand-sub">品质电商</span>
        </span>
      </div>
      <h2 class="register-title">注册账号</h2>
      <div class="type-group" role="tablist" aria-label="注册身份">
        <button
          type="button"
          role="tab"
          class="type-option"
          :class="{ 'is-active': accountType === 'MERCHANT' }"
          :aria-selected="accountType === 'MERCHANT'"
          @click="accountType = 'MERCHANT'"
        >商家注册</button>
        <button
          type="button"
          role="tab"
          class="type-option"
          :class="{ 'is-active': accountType === 'CONSUMER' }"
          :aria-selected="accountType === 'CONSUMER'"
          @click="accountType = 'CONSUMER'"
        >消费者注册</button>
      </div>
      <el-form :key="accountType" label-position="top" class="register-form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="账号" />
        </el-form-item>
        <el-form-item v-if="accountType === 'MERCHANT'">
          <el-input v-model="form.shopName" size="large" placeholder="店铺名称" />
        </el-form-item>
        <el-form-item v-else>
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
    radial-gradient(880px 380px at 50% -12%, rgba(225, 37, 27, .07), transparent 62%),
    radial-gradient(640px 340px at 100% 110%, rgba(255, 103, 0, .05), transparent 60%),
    #f6f6f7;
}
.register-card {
  position: relative;
  width: 100%;
  max-width: 370px;
  padding: 32px 32px 26px;
  background: #fff;
  border: 1px solid #ececef;
  border-radius: 18px;
  box-shadow:
    0 1px 2px rgba(17, 24, 39, .04),
    0 24px 60px -24px rgba(17, 24, 39, .18);
  overflow: hidden;
  animation: cardIn .7s cubic-bezier(.16, 1, .3, 1) both;
}
.register-card::before {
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
.register-title {
  margin: 20px 0 16px;
  color: var(--mall-text);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: .5px;
}
.type-group {
  position: relative;
  display: flex;
  width: 100%;
  padding: 4px;
  margin-bottom: 16px;
  border-radius: 12px;
  background: #f1f2f4;
}
/* 白色滑块：切换时在两个选项间平滑滑动 */
.type-group::before {
  content: '';
  position: absolute;
  top: 4px;
  bottom: 4px;
  left: 4px;
  width: calc(50% - 4px);
  border-radius: 9px;
  background: #fff;
  transform: translateX(0);
  transition: transform .36s cubic-bezier(.22, 1, .36, 1);
  pointer-events: none;
}
.type-group:has(.type-option:nth-child(2).is-active)::before {
  transform: translateX(100%);
}
.type-option {
  position: relative;
  z-index: 1;
  flex: 1;
  height: 36px;
  margin: 0;
  padding: 0;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: #5b6470;
  font-family: inherit;
  font-size: 14px;
  font-weight: 500;
  line-height: 36px;
  cursor: pointer;
  outline: none;
  -webkit-appearance: none;
  appearance: none;
  transition: color .26s ease;
}
.type-option:hover { color: var(--mall-red); }
.type-option.is-active {
  color: var(--mall-red);
  font-weight: 600;
}
.type-option:focus-visible {
  outline: 2px solid rgba(225, 37, 27, .5);
  outline-offset: -2px;
}
/* 切换商家/消费者时表单重挂载，字段分段浮现，与登录框一致 */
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
  background: #f7f7f8;
  box-shadow: 0 0 0 1px #e6e8eb inset;
  transition: background-color .18s ease, box-shadow .18s ease;
}
.register-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #d5d8dd inset;
}
.register-form :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--mall-red) inset, 0 0 0 4px rgba(225, 37, 27, .10);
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
  background: linear-gradient(135deg, #e63329, #d21f15);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: .4em;
  text-indent: .4em;
  box-shadow: 0 10px 22px -10px rgba(225, 37, 27, .65);
  transition: background .18s ease, box-shadow .18s ease, transform .18s ease;
}
.submit-btn.el-button:hover {
  background: linear-gradient(135deg, #f04036, #dd241a);
  box-shadow: 0 12px 26px -10px rgba(225, 37, 27, .72);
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
.back-link:hover { color: var(--mall-red); }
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