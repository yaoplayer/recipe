import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { fileURLToPath, URL } from 'node:url';

// 构建产物直接写入 Spring Boot 的静态资源目录，由后端统一在 8080 端口托管；
// 开发时可用 npm run dev（5173），/api 代理到 8080。
export default defineConfig({
  plugins: [vue()],
  publicDir: 'public',
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://127.0.0.1:8080',
    },
  },
  build: {
    outDir: fileURLToPath(new URL('../src/main/resources/static', import.meta.url)),
    emptyOutDir: true,
    assetsDir: 'assets',
  },
});
