/**
 * 模块职责：把算法服务返回的 snake_case 响应归一化为前端友好的 camelCase 视图模型。
 *
 * 使用方式：
 *   const result = normalizePlanResult(rawResponse)   // rawResponse 来自 planApi.runPlan
 *   const search = normalizeSearchResult(rawResponse) // 来自 planApi.searchPath
 *
 * 设计说明：
 *   - 后端字段命名变化只需改这里，页面组件不受影响；
 *   - 缺失字段给出安全默认值，避免渲染时报 undefined；
 *   - 纯函数，不修改入参。
 */

function toNumber(value, fallback = 0) {
  const num = Number(value)
  return Number.isFinite(num) ? num : fallback
}

/** 规则报告归一化 */
function normalizeRuleReport(report) {
  if (!report || typeof report !== 'object') {
    return { feasible: true, totalPenalty: 0, summary: '未返回规则校验报告。', violations: [] }
  }
  return {
    feasible: Boolean(report.feasible),
    totalPenalty: toNumber(report.total_penalty),
    summary: report.summary ?? '',
    violations: (report.violations ?? []).map((violation) => ({
      ruleName: violation.rule_name ?? '',
      severity: violation.severity ?? 'SOFT',
      vehicleId: violation.vehicle_id ?? '',
      siteNo: violation.site_no ?? '',
      message: violation.message ?? '',
      penalty: toNumber(violation.penalty),
    })),
  }
}

/** 单车路线归一化 */
function normalizeRoute(route) {
  const stopSequence = Array.isArray(route.stop_sequence) ? route.stop_sequence : []
  const fullPath = Array.isArray(route.full_path) && route.full_path.length > 0 ? route.full_path : stopSequence
  const arrivalTimes = route.arrival_times && typeof route.arrival_times === 'object' ? route.arrival_times : {}

  return {
    vehicleId: route.vehicle_id ?? '',
    stopSequence,
    fullPath,
    totalLoad: toNumber(route.total_load),
    totalDistance: toNumber(route.total_distance),
    totalTimeMin: toNumber(route.total_time_min),
    arrivalTimes,
  }
}

/**
 * 配送规划响应归一化。
 * @param {object} raw 算法服务 PlanResponse
 */
export function normalizePlanResult(raw) {
  if (!raw || typeof raw !== 'object') return null
  return {
    algorithm: raw.algorithm ?? '',
    totalDistance: toNumber(raw.total_distance),
    totalTimeMin: toNumber(raw.total_time_min),
    routes: (raw.routes ?? []).map(normalizeRoute),
    convergenceHistory: (raw.convergence_history ?? []).map((value) => toNumber(value)),
    predictedTrafficFactor: toNumber(raw.predicted_traffic_factor, 1),
    ruleReport: normalizeRuleReport(raw.rule_report),
  }
}

/**
 * 最短路径响应归一化。
 * @param {object} raw 算法服务 SearchResponse
 */
export function normalizeSearchResult(raw) {
  if (!raw || typeof raw !== 'object') return null
  return {
    reachable: Boolean(raw.reachable),
    algorithm: raw.algorithm ?? '',
    path: Array.isArray(raw.path) ? [...raw.path] : [],
    totalDistance: toNumber(raw.total_distance, -1),
    totalTimeMin: toNumber(raw.total_time_min, -1),
  }
}
