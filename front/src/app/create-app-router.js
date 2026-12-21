/**
 * 模块职责：创建 Vue Router 实例（默认使用 HTML5 History 模式）并注册全局登录/角色守卫。
 *
 * 使用方式：
 *   const router = createAppRouter({ authStore })
 */

import { createRouter, createWebHistory } from 'vue-router'
import {
  getRoleHomePath,
  isRouteAllowedForRole,
  isSupportedRole,
  routes,
} from './routes.js'

const APP_TITLE = '快送智配 · 配送路径规划平台'

/**
 * @param {{ history?: object, authStore?: object }} [options]
 */
export function createAppRouter({
  history = createWebHistory(import.meta.env.BASE_URL),
  authStore,
} = {}) {
  const router = createRouter({
    history,
    routes,
    scrollBehavior: () => ({ top: 0 }),
  })

  router.beforeEach((to) => {
    const loggedIn = Boolean(authStore?.getToken?.())
    const currentRole = authStore?.role?.value ?? ''
    const requiresAuth = to.matched.some((record) => record.meta?.requiresAuth)
    const guestOnly = to.matched.some((record) => record.meta?.guestOnly)

    if (requiresAuth && !loggedIn) {
      return {
        name: 'login',
        query: to.fullPath && !['/', '/dashboard'].includes(to.fullPath)
          ? { redirect: to.fullPath }
          : undefined,
      }
    }

    // 本地会话缺少有效角色时不能进入任何角色页面；清理后重新认证。
    if (loggedIn && !isSupportedRole(currentRole)) {
      authStore?.clearSession?.()
      return { name: 'login' }
    }

    if (guestOnly && loggedIn) {
      return { path: getRoleHomePath(currentRole) }
    }

    // 根路由没有固定首页，按当前角色选择工作台或我的包裹。
    if (to.path === '/') {
      return { path: getRoleHomePath(currentRole) }
    }

    if (!isRouteAllowedForRole(to, currentRole)) {
      return { path: getRoleHomePath(currentRole) }
    }

    return true
  })

  router.afterEach((to) => {
    if (typeof document !== 'undefined') {
      document.title = to.meta?.title ? `${to.meta.title} - ${APP_TITLE}` : APP_TITLE
    }
  })

  return router
}
