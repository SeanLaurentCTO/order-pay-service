import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue(), vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    // 开发代理（F1 / R2）：浏览器只访问 5173，/api 开头的请求由 Vite 转发给后端 8080。
    // 对浏览器来说页面和接口同源，不会触发跨域，后端不用加 CORS 配置。
    // 部署时由 nginx 做同样的转发（F7），所以前端代码里一律只写相对路径 /api/...
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
