/**
 * 模块职责：配送规划相关的数据访问（对应后端 /api/plan）。
 *
 * 接口契约：
 *   POST /plan/run          body: PlanRequest         -> PlanResponse
 *   POST /plan/search       body: SearchRequest       -> SearchResponse
 *   POST /plan/connectivity body: ConnectivityRequest -> ConnectivityResponse
 *   POST /plan/route/adjust body: RouteAdjustRequest  -> PlanResponse
 */

export function createPlanApi(http) {
  return {
    /** @param {object} request 由 domain/plan/plan-request.js 构建的规划请求体 */
    runPlan(request) {
      return http.post('/plan/run', request)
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
