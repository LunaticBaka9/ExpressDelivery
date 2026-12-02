/**
 * 模块职责：配送规划相关的数据访问（对应后端 /api/plan，底层转发至算法微服务）。
 *
 * 使用方式：
 *   const planApi = createPlanApi(http)
 *   const result = await planApi.runPlan(planRequest)     // GA/SA/贪心规划
 *   const path = await planApi.searchPath(searchRequest)  // Dijkstra / A* 最短路径
 *
 * 接口契约：
 *   POST /plan/run    body: PlanRequest  -> PlanResponse
 *   POST /plan/search body: SearchRequest -> SearchResponse
 *
 * 注意：请求体/响应体的字段命名（snake_case）转换属于领域层职责，
 *      本模块只负责按原样传输，不在这里做业务映射。
 */

export function createPlanApi(http) {
  return {
    /** @param {object} request 由 domain/plan/plan-request.js 构建的算法请求体 */
    runPlan(request) {
      return http.post('/plan/run', request)
    },
    /** @param {object} request 由 domain/plan/plan-request.js 构建的最短路径请求体 */
    searchPath(request) {
      return http.post('/plan/search', request)
    },
  }
}
