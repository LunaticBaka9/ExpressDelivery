/**
 * 模块职责：封装 HTTP 传输细节，向 API 模块提供语义化的 get/post/put/delete/download。
 *
 * 使用方式：
 *   const http = createHttpClient({ baseURL: '/api', timeout: 15000, getToken, onUnauthorized })
 *   const centers = createCenterApi(http)
 *
 * 设计说明：
 *   - 依赖注入：axios 实例工厂 `createInstance`、令牌读取 `getToken` 与未授权回调 `onUnauthorized` 均由外部传入；
 *   - 统一解包后端 Result<T> 信封：{ code, message, data } -> data；
 *   - 自动兼容 FormData 文件上传与 Blob 文件下载（下载失败时也会尝试解析 JSON 错误体）；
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

/** 从 Content-Disposition 响应头解析文件名（兼容 filename* UTF-8 与普通 filename） */
function parseFilenameFromDisposition(disposition) {
  if (!disposition || typeof disposition !== 'string') return ''
  const utf8Match = disposition.match(/filename\*\s*=\s*UTF-8''([^;]+)/i)
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1].trim())
    } catch {
      return utf8Match[1].trim()
    }
  }
  const plainMatch = disposition.match(/filename\s*=\s*"?([^";]+)"?/i)
  return plainMatch?.[1]?.trim() || ''
}

/** 当 responseType='blob' 返回 JSON 错误体时，解析出可读的后端错误信息 */
async function resolveBlobError(error) {
  const blob = error?.response?.data
  if (typeof Blob !== 'undefined' && blob instanceof Blob) {
    try {
      const text = await blob.text()
      const parsed = JSON.parse(text)
      if (parsed && typeof parsed === 'object' && parsed.message) {
        return new ApiError(parsed.message, {
          code: parsed.code ?? null,
          status: error.response.status,
          cause: error,
        })
      }
    } catch {
      // 非 JSON 内容则走默认归一化
    }
  }
  return normalizeApiError(error)
}

/**
 * 创建 HTTP 客户端。
 * @param {object} options
 * @param {string} options.baseURL 接口基础路径，例如 /api
 * @param {number} [options.timeout] 超时毫秒数
 * @param {Function} [options.getToken] 动态获取当前登录 Token
 * @param {Function} [options.onUnauthorized] 收到 401 响应时的回调
 * @param {Function} [options.createInstance] axios 实例工厂（便于测试注入）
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
  })

  function buildHeaders(config) {
    const token = typeof getToken === 'function' ? getToken() : ''
    const mergedHeaders = { ...(config.headers ?? {}) }
    if (token && !mergedHeaders.Authorization) {
      mergedHeaders.Authorization = `Bearer ${token}`
    }
    const isFormData = typeof FormData !== 'undefined' && config.data instanceof FormData
    if (isFormData) {
      // 交由浏览器自动生成 multipart/form-data 及 boundary
      delete mergedHeaders['Content-Type']
      delete mergedHeaders['content-type']
    } else if (!mergedHeaders['Content-Type'] && !mergedHeaders['content-type'] && config.data !== undefined) {
      mergedHeaders['Content-Type'] = 'application/json'
    }
    return mergedHeaders
  }

  function handleUnauthorized(normalized) {
    if ((normalized.status === 401 || normalized.code === 401) && typeof onUnauthorized === 'function') {
      onUnauthorized(normalized)
    }
  }

  async function request(config) {
    try {
      const response = await instance.request({ ...config, headers: buildHeaders(config) })
      return unwrapResult(response)
    } catch (error) {
      const normalized = normalizeApiError(error)
      handleUnauthorized(normalized)
      throw normalized
    }
  }

  async function download(url, config = {}) {
    try {
      const response = await instance.request({
        ...config,
        url,
        method: 'get',
        responseType: 'blob',
        headers: buildHeaders(config),
      })
      const disposition =
        response?.headers?.['content-disposition'] ?? response?.headers?.['Content-Disposition'] ?? ''
      return {
        blob: response.data,
        filename: parseFilenameFromDisposition(disposition),
        contentType: response?.headers?.['content-type'] ?? '',
      }
    } catch (error) {
      const normalized = await resolveBlobError(error)
      handleUnauthorized(normalized)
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
    download,
  }
}
