/**
 * 模块职责：管理前端登录会话（token / user / expireAt）的本地持久化与响应式状态。
 *
 * 使用方式：
 *   const authStore = createAuthStore()
 *   authStore.setSession({ token, user, expireAt })
 *   authStore.isAuthenticated() // true
 */

import { computed, ref } from 'vue'

const STORAGE_KEY = 'express-delivery:auth-session'

function readStoredSession(storage) {
  if (!storage) return null
  try {
    const raw = storage.getItem(STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed.token !== 'string' || !parsed.token.trim()) {
      return null
    }
    if (parsed.expireAt && Date.now() > new Date(parsed.expireAt).getTime()) {
      storage.removeItem(STORAGE_KEY)
      return null
    }
    return parsed
  } catch {
    return null
  }
}

/**
 * 创建响应式认证会话存储实例。
 * @param {{ storage?: Storage }} [options]
 */
export function createAuthStore({ storage = typeof window !== 'undefined' ? window.localStorage : null } = {}) {
  const session = ref(readStoredSession(storage))

  const token = computed(() => session.value?.token ?? '')
  const user = computed(() => session.value?.user ?? null)
  const role = computed(() => session.value?.user?.role ?? '')
  const isAuthenticated = computed(() => Boolean(token.value))

  function setSession(payload) {
    if (!payload?.token) {
      clearSession()
      return
    }
    const next = {
      token: payload.token,
      user: payload.user ?? null,
      expireAt: payload.expireAt ?? null,
    }
    session.value = next
    storage?.setItem(STORAGE_KEY, JSON.stringify(next))
  }

  function updateUser(nextUser) {
    if (!session.value) return
    setSession({
      ...session.value,
      user: nextUser,
    })
  }

  function clearSession() {
    session.value = null
    storage?.removeItem(STORAGE_KEY)
  }

  function getToken() {
    if (session.value?.expireAt && Date.now() > new Date(session.value.expireAt).getTime()) {
      clearSession()
      return ''
    }
    return session.value?.token ?? ''
  }

  return {
    session,
    token,
    user,
    role,
    isAuthenticated,
    setSession,
    updateUser,
    clearSession,
    getToken,
  }
}
