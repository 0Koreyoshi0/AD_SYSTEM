<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { BizError, request } from '../api/request'
import { useAuth } from '../composables/useAuth'

interface LoginResponse {
  token: string
  uid: string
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
    const data = await request.post<LoginResponse>('/api/viewer/login', { ...form })
    save(data.token, { mid: 0, role: 'VIEWER', name: form.username, uid: data.uid })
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
  <el-card class="login">
    <template #header>观众登录</template>
    <el-form label-width="72px" @submit.prevent>
      <el-form-item label="账号">
        <el-input v-model="form.username" placeholder="reader1" />
      </el-form-item>
      <el-form-item label="密码">
        <el-input v-model="form.password" type="password" show-password />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" @click="submit">登录</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<style scoped>
.login {
  max-width: 420px;
  margin: 48px auto;
}
</style>
