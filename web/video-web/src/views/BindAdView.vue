<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { bindViewer } from '../api/video'
import { useAuth } from '../composables/useAuth'

/**
 * 广告点击 → 电商登录页 → 登录成功后回到这里完成绑定，再跳到广告商品页。
 * 参数：uid = 电商账号的全局 UID；to = 广告落地页（商品详情页）。
 */
const route = useRoute()
const { user, save, token } = useAuth()
const loading = ref(true)

onMounted(async () => {
  const uid = typeof route.query.uid === 'string' ? route.query.uid : ''
  const to = typeof route.query.to === 'string' ? route.query.to : ''
  if (!uid || !token.value) {
    loading.value = false
    return
  }
  try {
    await bindViewer(uid)
    const current = user.value
    if (current) {
      save(token.value, { ...current, uid, boundUid: uid })
    }
    ElMessage.success('已绑定电商账号，正在跳转商品详情')
  } catch {
    /* 绑定失败也照常跳商品页：用户已登录电商站，能看到商品 */
  }
  loading.value = false
  if (to) {
    window.location.href = to
  }
})
</script>

<template>
  <div v-loading="loading" class="bind-page"></div>
</template>

<style scoped>
.bind-page {
  min-height: 60vh;
}
</style>
