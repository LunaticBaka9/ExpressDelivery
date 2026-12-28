/**
 * 模块职责：配送规划相关的数据访问（对应后端 /api/plan）。
 *
 * 接口契约：
 *   POST /plan/run          body: PlanRequest         -> PlanResponse
 *   POST /plan/search       body: SearchRequest       -> SearchResponse
 *   POST /plan/connectivity body: ConnectivityRequest -> ConnectivityResponse
 *   POST /plan/route/adjust body: RouteAdjustRequest  -> PlanResponse
 */

export function createPlanApi(http, session = () => null) {
  let recent

  return {
    // 仅缓存当前会话最近一次成功提交的规划输入，供分析页只读复用。
    analyze(mode, input) {
      return http.post('/plan/demo/' + mode, input)
    },
    lastScenario() {
      return recent?.session === session() ? recent?.request : null
    },
    async runPlan(request) {
      const owner = session()
      const result = await http.post('/plan/run', request)
      recent = { session: owner, request }
      return result
    },
    /** @param {object} request 由 domain/plan/plan-request.js 构建的最短路径请求体 */
    searchPath(request) {
      return http.post('/plan/search', request)
    },
    /** @param {object} request 由 domain/plan/plan-request.js 构建的连通性检查请求体 */
    checkConnectivity(request) {
      return http.post('/plan/connectivity', request)
    },
    /** @param {object} request 由 domain/plan/plan-request.js 构建的路线动态调整请求体 */
    adjustRoute(request) {
      return http.post('/plan/route/adjust', request)
    },
  }
}
