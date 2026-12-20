// 样式顺序有意义：字体 → 变量 → Element Plus 主题 → 全局样式（后面的覆盖前面的）
import '@fontsource-variable/archivo/wdth.css' // 含字重和宽度两个轴；默认的 index.css 没有宽度轴
import './styles/tokens.css'
import './styles/element-theme.scss'
import './styles/base.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import App from './App.vue'
import router from './router'
import { configureHttp } from './api/http'
import { useAuthStore } from './stores/auth'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn }) // 组件内置文字（分页、日期等）使用中文

// 把"取 token"和"401 怎么办"注入请求层（F1 / R3）。
// 请求层不直接 import store 和 router，避免模块之间互相引用。
const auth = useAuthStore()
configureHttp({
  getToken: () => auth.token,
  onUnauthorized: () => {
    auth.logout()
    const current = router.currentRoute.value
    if (current.name !== 'login') {
      router.push({ name: 'login', query: { redirect: current.fullPath } })
    }
  },
})

app.mount('#app')
