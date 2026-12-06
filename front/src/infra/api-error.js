/**
 * 模块职责：统一的 API 错误模型与错误归一化。
 *
 * 使用方式：
 *   import { normalizeApiError } from '../infra/api-error.js'
 *   try { await api.list() } catch (error) { const err = normalizeApiError(error); ElMessage.error(err.message) }
 *
 * 设计说明：
 *   - 网络错误、超时、HTTP 非 2xx、后端 Result.code !== 200 全部被归一化为 ApiError，
 *     这样 UI 层只需要处理一种错误类型，不需要感知 axios 细节。
 *   - 本模块不写 console、不弹窗，属于纯数据层工具。
 */

/** 业务/网络统一错误类型，携带后端 code 与 HTTP 状态方便上层区分 */
export class ApiError extends Error {
    constructor(message, {code = null, status = null, cause = null} = {}) {
        super(message)
        this.name = 'ApiError'
        this.code = code
        this.status = status
        this.cause = cause
    }
}

/**
 * 将任意异常转换为 ApiError。
 * @param {unknown} error 捕获到的异常
 * @returns {ApiError} 带可读中文信息的统一错误
 */
export function normalizeApiError(error) {
    if (error instanceof ApiError) {
        return error
    }

    if (error?.response) {
        const body = error.response.data
        const message =
            body && typeof body === 'object' && body.message
                ? body.message
                : `接口请求失败（HTTP ${error.response.status}）`
        return new ApiError(message, {
            code: body && typeof body === 'object' ? body.code ?? null : null,
            status: error.response.status,
            cause: error,
        })
    }

    if (error?.code === 'ECONNABORTED') {
        return new ApiError('接口请求超时，请检查后端与算法服务是否已启动。', {
            code: 'TIMEOUT',
            cause: error,
        })
    }

    if (error?.request) {
        return new ApiError('无法连接后端服务，请确认 Spring Boot 与算法服务已启动。', {
            code: 'NETWORK',
            cause: error,
        })
    }

    return new ApiError(error?.message || '未知接口错误', {cause: error})
}
