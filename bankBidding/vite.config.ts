import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * rpx → CSS 变量长度。
 * 手机：1rpx = 100vw / 750；PC：手机壳固定 420px，1rpx = 420px / 750。
 * 这样页面里的 rpx 尺寸不用改，两端都按 750 设计稿等比缩放。
 */
function rpxPlugin() {
  const RE = /(-?\d*\.?\d+)rpx/g
  return {
    postcssPlugin: 'dsh-rpx',
    Declaration(decl: any) {
      if (!decl.value || decl.value.indexOf('rpx') < 0) return
      decl.value = decl.value.replace(RE, (_m: string, n: string) => `calc(var(--rpx) * ${n})`)
    },
  }
}

export default defineConfig({
  // 部署在 nginx 的 /bankBidding/ 路径下（前端名字就是 bankBidding）
  base: '/bankBidding/',
  plugins: [vue()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  css: {
    postcss: { plugins: [rpxPlugin()] },
    preprocessorOptions: {
      scss: {
        api: 'modern-compiler',
        loadPaths: [fileURLToPath(new URL('./src/styles', import.meta.url))],
        additionalData: '@use "tokens" as *;\n',
      },
    },
  },
  server: {
    port: 5173,
    host: true,
    // 允许公网隧道域名（cloudflared 等）访问
    allowedHosts: true,
    proxy: {
      // 部署在 nginx 的 /bankBidding/ 下；后端 context-path 也是 /bankBidding，代理时保留路径
      '/bankBidding/api': {
        target: 'http://127.0.0.1:8091',
        changeOrigin: true,
      },
    },
  },
  preview: {
    port: 5173,
    host: true,
    allowedHosts: true,
    proxy: {
      '/bankBidding/api': {
        target: 'http://127.0.0.1:8091',
        changeOrigin: true,
      },
    },
  },
  build: {
    // 兼容微信/企微内置浏览器（X5 内核较老，不能直接上 ES2020 语法）
    target: 'es2015',
    outDir: 'dist',
    chunkSizeWarningLimit: 1200,
  },
} as any)