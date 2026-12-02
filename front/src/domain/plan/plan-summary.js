/**
 * 模块职责：由规划结果派生页面 KPI 指标（纯函数）。
 *
 * 使用方式：
 *   const summary = summarizePlanResult(result)   // 与 usePlanRunner 的 computed 配合
 *
 * 说明：只做聚合计算，不涉及格式化与展示；距离/时间文本格式化在 utils/formatters.js。
 */

/** 安全数组 */
function asArray(value) {
  return Array.isArray(value) ? value : []
}

/**
 * @param {ReturnType<import('./plan-result.js').normalizePlanResult>} result
 */
export function summarizePlanResult(result) {
  if (!result) return null

  const routes = asArray(result.routes)
  const violations = asArray(result.ruleReport?.violations)

  // 每条路线 stop_sequence 形如 [中心, 配送点..., 中心]，去掉首尾中心即为配送点数
  const stopCount = routes.reduce(
    (total, route) => total + Math.max(0, asArray(route.stopSequence).length - 2),
    0,
  )
  const totalLoad = routes.reduce((total, route) => total + Number(route.totalLoad ?? 0), 0)
  // 算法服务的 total_time_min 表示“当日分钟数”（含等待时间窗），
  // 因此多车合计没有意义，取所有车辆中最晚的返回时刻作为完成时刻。
  const makespanMin = routes.reduce(
    (latest, route) => Math.max(latest, Number(route.totalTimeMin ?? 0)),
    0,
  )
  const hardViolationCount = violations.filter((violation) => violation.severity === 'HARD').length

  return {
    algorithm: result.algorithm,
    totalDistance: Number(result.totalDistance ?? 0),
    totalTimeMin: Number(result.totalTimeMin ?? 0),
    makespanMin,
    routeCount: routes.length,
    stopCount,
    totalLoad,
    predictedTrafficFactor: Number(result.predictedTrafficFactor ?? 1),
    feasible: Boolean(result.ruleReport?.feasible),
    violationCount: violations.length,
    hardViolationCount,
    softViolationCount: violations.length - hardViolationCount,
  }
}
