/**
 * 模块职责：最短路径搜索的运行编排——校验 -> 构建请求 -> 调用 /plan/search -> 归一化结果。
 *
 * 使用方式：
 *   const search = usePathSearch({ planApi: services.plan })
 *   const res = await search.search({ nodes, edges, startNo: 'A01', endNo: 'D01', algorithm: 'dijkstra' })
 *
 * 依赖注入：planApi 由调用方提供，本模块不关心 HTTP 细节。
 * 复用：loading / error / data 的异步状态流转交给通用 useAsyncTask，避免重复实现竞态处理。
 */

import { ref } from 'vue'
import { useAsyncTask } from './use-async-task.js'
import { buildSearchRequest } from '../domain/plan/plan-request.js'
import { validateSearchInput } from '../domain/plan/plan-validator.js'
import { normalizeSearchResult } from '../domain/plan/plan-result.js'

/**
 * @param {{ planApi: { searchPath: Function } }} options
 */
export function usePathSearch({ planApi }) {
  const validationErrors = ref([])

  // 任务执行函数：请求算法服务并归一化为前端视图模型
  const task = useAsyncTask(async (request) => {
    const raw = await planApi.searchPath(request)
    return normalizeSearchResult(raw)
  })

  /**
   * 执行最短路径搜索。
   * @param {{ nodes: object[], edges: object[], startNo: string, endNo: string, algorithm: string }} input
   */
  async function search(input) {
    validationErrors.value = []

    const validation = validateSearchInput(input)
    if (!validation.valid) {
      validationErrors.value = validation.errors
      return { ok: false, validationErrors: validation.errors }
    }

    const response = await task.run(buildSearchRequest(input))
    if (!response.ok) {
      return { ok: false, error: response.error }
    }
    return { ok: true, data: response.data }
  }

  /** 清空搜索结果与校验错误 */
  function clear() {
    task.reset()
    validationErrors.value = []
  }

  return {
    result: task.data,
    loading: task.loading,
    error: task.error,
    validationErrors,
    search,
    clear,
  }
}
