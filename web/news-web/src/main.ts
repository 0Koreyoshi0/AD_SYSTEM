import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import { setUnauthorizedHandler } from './api/request'
import { useAuth } from './composables/useAuth'

setUnauthorizedHandler(() => {
  useAuth().logout()
  void router.push({ name: 'login' })
})

createApp(App).use(ElementPlus).use(router).mount('#app')
