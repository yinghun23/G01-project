import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      // 开发环境把 /api 转发到本机后端，避免跨域
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        // 后端 CORS 白名单默认只有 http://localhost:5173；用 http://127.0.0.1:5173 打开时
        // 浏览器会带 Origin: http://127.0.0.1:5173，导致 POST 预检/请求被 403。
        // 这里由开发代理统一改写为白名单里的 localhost 来源（仅开发服务器生效，不影响生产 Nginx）。
        configure(proxy) {
          proxy.on('proxyReq', (proxyReq) => {
            proxyReq.setHeader('origin', 'http://localhost:5173')
            proxyReq.setHeader('referer', 'http://localhost:5173/')
          })
        },
      },
    },
  },
})