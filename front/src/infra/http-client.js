/**
 * 模块职责：封装 HTTP 传输细节，向 API 模块提供语义化的 get/post/put/delete。
 *
 * 使用方式：
 *   const http = createHttpClient({ baseURL: '/api', timeout: 15000, getToken, onUnauthorized })
 *   const centers = createCenterApi(http)   // API 模块只依赖注入进来的 http
 *
 * 设计说明：
 *   - 依赖注入：axios 实例工厂 `createInstance`、令牌读取 `getToken` 与未授权回调 `onUnauthorized` 均由外部传入；
 *   - 统一解包后端 Result<T> 信封：{ code, message, data } -> data；
 *   - 所有异常交给 normalizeApiError 归一化为 ApiError，遇到 401 自动回调通知清理登录态。
 */

import axios from 'axios'
import { ApiError, normalizeApiError } from './api-error.js'

/**
 * 解包后端统一返回结构。
 * 后端接口返回 { code: 200, message, data }，非 200 视为业务失败。
 */
function unwrapResult(response) {
  const body = response?.data
  if (body && typeof body === 'object' && 'code' in body && 'data' in body) {
    if (body.code !== 200) {
      throw new ApiError(body.message || '接口返回业务错误', {
        code: body.code,
        status: response.status,
      })
    }
    return body.data
  }
  return body
}

/**
 * 创建 HTTP 客户端。
 * @param {object} options
 * @param {string} options.baseURL 接口基础路径，例如 /api
 * @param {number} [options.timeout] 超时毫秒数
 * @param {Function} [options.getToken] 动态获取当前登录 Token
 * @param {Function} [options.onUnauthorized] 收到 401 响应时的回调
 * @param {Function} [options.createInstance] axios 实例工厂（便于测试注入）
 * @returns {{ get: Function, post: Function, put: Function, delete: Function, instance: object }}
 */
export function createHttpClient({
  baseURL,
  timeout = 15000,
  getToken,
  onUnauthorized,
  createInstance = axios.create,
} = {}) {
  const instance = createInstance({
    baseURL,
    timeout,
    headers: { 'Content-Type': 'application/json' },
  })

  async function request(config) {
    const token = typeof getToken === 'function' ? getToken() : ''
    const mergedHeaders = { ...(config.headers ?? {}) }
    if (token && !mergedHeaders.Authorization) {
      mergedHeaders.Authorization = `Bearer ${token}`
    }

    try {
      const response = await instance.request({ ...config, headers: mergedHeaders })
      return unwrapResult(response)
    } catch (error) {
      const normalized = normalizeApiError(error)
      if ((normalized.status === 401 || normalized.code === 401) && typeof onUnauthorized === 'function') {
        onUnauthorized(normalized)
      }
      throw normalized
    }
  }

  return {
    instance,
    get(url, config = {}) {
      return request({ ...config, url, method: 'get' })
    },
    post(url, data, config = {}) {
      return request({ ...config, url, data, method: 'post' })
    },
    put(url, data, config = {}) {
      return request({ ...config, url, data, method: 'put' })
    },
    delete(url, config = {}) {
      return request({ ...config, url, method: 'delete' })
    },
  }
}
