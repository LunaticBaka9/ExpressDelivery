/**
 * 模块职责：把算法服务返回的 snake_case 响应归一化为前端友好的 camelCase 视图模型。
 */

function toNumber(value, fallback = 0) {
  const num = Number(value)
  return Number.isFinite(num) ? num : fallback
}

function normalizeGraphSummary(summary) {
  if (!summary || typeof summary !== 'object') return null
  return {
    vertexCount: toNumber(summary.vertex_count),
    openEdgeCount: toNumber(summary.open_edge_count),
    closedEdgeCount: toNumber(summary.closed_edge_count),
    connected: Boolean(summary.connected),
    matrixSymmetric: summary.matrix_symmetric !== false,
    unreachableSites: Array.isArray(summary.unreachable_sites) ? [...summary.unreachable_sites] : [],
  }
}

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

function normalizeStopChainNode(item, index) {
  return {
    orderIndex: toNumber(item.order_index, index),
    siteNo: item.site_no ?? '',
    siteName: item.site_name ?? item.site_no ?? '',
    siteType: item.site_type ?? 'DELIVERY_POINT',
    prevSiteNo: item.prev_site_no ?? null,
    nextSiteNo: item.next_site_no ?? null,
    weight: toNumber(item.weight),
    priority: toNumber(item.priority, 1),
    legDistance: toNumber(item.leg_distance),
    legTimeMin: toNumber(item.leg_time_min),
    cumulativeDistance: toNumber(item.cumulative_distance),
    cumulativeLoad: toNumber(item.cumulative_load),
    arrivalTimeMin: toNumber(item.arrival_time_min),
    departureTimeMin: toNumber(item.departure_time_min),
    legPath: Array.isArray(item.leg_path) ? [...item.leg_path] : [],
  }
}

function normalizeRoute(route) {
  const stopSequence = Array.isArray(route.stop_sequence) ? route.stop_sequence : []
  const fullPath = Array.isArray(route.full_path) && route.full_path.length > 0 ? route.full_path : stopSequence
  const arrivalTimes = route.arrival_times && typeof route.arrival_times === 'object' ? route.arrival_times : {}
  const stopChain = Array.isArray(route.stop_chain)
    ? route.stop_chain.map(normalizeStopChainNode)
    : []

  return {
    vehicleId: route.vehicle_id ?? '',
    stopSequence,
    stopChain,
    fullPath,
    totalLoad: toNumber(route.total_load),
    totalDistance: toNumber(route.total_distance),
    totalTimeMin: toNumber(route.total_time_min),
    arrivalTimes,
  }
}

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
    graphSummary: normalizeGraphSummary(raw.graph_summary),
  }
}

export function normalizeSearchResult(raw) {
  if (!raw || typeof raw !== 'object') return null
  const path = Array.isArray(raw.path) ? [...raw.path] : []
  const transitNodes = Array.isArray(raw.transit_nodes)
    ? [...raw.transit_nodes]
    : path.length > 2
      ? path.slice(1, -1)
      : []

  return {
    reachable: Boolean(raw.reachable),
    algorithm: raw.algorithm ?? '',
    path,
    transitNodes,
    hopCount: toNumber(raw.hop_count, Math.max(0, path.length - 1)),
    totalDistance: toNumber(raw.total_distance, -1),
    totalTimeMin: toNumber(raw.total_time_min, -1),
    edgeSegments: (raw.edge_segments ?? []).map((seg) => ({
      fromNo: seg.from_no ?? '',
      toNo: seg.to_no ?? '',
      distance: toNumber(seg.distance),
      timeMin: toNumber(seg.time_min),
      roadLevel: seg.road_level ?? 'NORMAL',
      geometry: Array.isArray(seg.geometry) ? seg.geometry : null,
    })),
    graphSummary: normalizeGraphSummary(raw.graph_summary),
  }
}
