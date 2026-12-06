/**
 * 模块职责：向组件暴露登录、注册、登出与当前用户信息（基于注入的 services.auth / services.authStore）。
 */

import { useServices } from './use-services.js'

export function useAuth() {
  const { auth, authStore } = useServices()

  async function login(credentials) {
    const data = await auth.login(credentials)
    authStore.setSession(data)
    return data
  }

  async function register(payload) {
    const data = await auth.register(payload)
    authStore.setSession(data)
    return data
  }

  async function logout() {
    try {
      if (authStore.getToken()) {
        await auth.logout()
      }
    } catch {
      // 即便后端会话已过期，本地也必须彻底清理
    } finally {
      authStore.clearSession()
    }
  }

  async function refreshMe() {
    const profile = await auth.me()
    authStore.updateUser(profile)
    return profile
  }

  return {
    user: authStore.user,
    role: authStore.role,
    token: authStore.token,
    isAuthenticated: authStore.isAuthenticated,
    login,
    register,
    logout,
    refreshMe,
  }
}
