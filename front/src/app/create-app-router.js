/**
 * 模块职责：创建 Vue Router 实例（路由历史模式可注入，便于测试或切换 hash/history）。
 *
 * 使用方式：
 *   const router = createAppRouter()                 // 默认 hash 模式，无需服务端 rewrite
 *   const router = createAppRouter({ history: createWebHistory() })
 *
 * 说明：路由表来自 routes.js；本模块只负责实例化与滚动行为。
 */

import { createRouter, createWebHashHistory } from 'vue-router'
import { routes } from './routes.js'

/**
 * @param {{ history?: object }} [options]
 */
export function createAppRouter({ history = createWebHashHistory() } = {}) {
  return createRouter({
    history,
    routes,
    scrollBehavior: () => ({ top: 0 }),
  })
}
