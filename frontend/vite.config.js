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
  build: {
    // Element Plus 全量引入会生成一个 1MB+ 的主包，按依赖拆分成可长期缓存的 vendor chunk
    // 拆完后仅剩 element-plus 自身这一个第三方大包（约 800kB），再按组件细分易产生循环依赖，故放宽阈值
    chunkSizeWarningLimit: 900,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!/node_modules[\\/]/.test(id)) return
          if (/[\\/]@element-plus[\\/]/.test(id)) return 'element-icons'
          if (/[\\/]element-plus[\\/]/.test(id)) return 'element-plus'
          if (/[\\/](vue|vue-router|pinia|@vue)[\\/]/.test(id)) return 'vue-vendor'
          return 'vendor'
        },
      },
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