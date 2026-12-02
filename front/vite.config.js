/**
 * 模块职责：Vite 构建与开发服务器配置（Vue 插件、路径别名、后端 API 代理）。
 *
 * 使用方式：
 *   npm run dev    开发模式，/api 请求代理到 VITE_PROXY_TARGET（默认 http://localhost:8080）
 *   npm run build  生产构建
 *
 * 说明：代理目标通过环境变量注入，避免把后端地址硬编码在业务代码中。
 */

import {fileURLToPath, URL} from 'node:url'
import vue from '@vitejs/plugin-vue'
import {defineConfig} from 'vite'

/** 后端 Spring Boot 地址，可通过 VITE_PROXY_TARGET 覆盖（例如联调 mock 服务） */
const proxyTarget = process.env.VITE_PROXY_TARGET || 'http://localhost:8080'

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
            '/api': {
                target: proxyTarget,
                changeOrigin: true,
            },
        },
    },
})
