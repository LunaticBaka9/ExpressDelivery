/**
 * 模块职责：把前端场景模型转换为算法服务的请求体（camelCase -> snake_case），纯函数。
 *
 * 使用方式：
 *   import { buildPlanRequest, buildSearchRequest } from '../domain/plan/plan-request.js'
 *   const request = buildPlanRequest(scenario)   // 传给 planApi.runPlan(request)
 *
 * 设计说明：
 *   - 字段映射集中在此，页面与 API 层都不需要了解算法服务的命名规则；
 *   - 数值统一做兜底转换，避免 undefined/NaN 进入 JSON 导致后端 422；
 *   - 环境特征与车辆参数均由调用方传入，不在本模块读取配置。
 */

/** 安全数值 */
function toNumber(value, fallback = 0) {
  const num = Number(value)
  return Number.isFinite(num) ? num : fallback
}

/** 安全整数 */
function toInt(value, fallback = 0) {
  return Math.round(toNumber(value, fallback))
}

/** 站点模型 -> 算法 NodeDTO */
function toNodePayload(node) {
  return {
    site_no: node.siteNo,
    site_name: node.siteName ?? node.siteNo,
    site_type: node.siteType ?? 'DELIVERY_POINT',
    coord_x: toNumber(node.coordX),
    coord_y: toNumber(node.coordY),
    demand: Math.max(0, toNumber(node.demand)),
    weight: Math.max(0, toNumber(node.weight)),
    priority: Math.min(3, Math.max(1, toInt(node.priority, 1))),
    earliest_minute: Math.max(0, toInt(node.earliestMinute)),
    latest_minute: Math.max(0, toInt(node.latestMinute, 1440)),
    service_min: Math.max(0, toNumber(node.serviceMin)),
  }
}

/** 路段模型 -> 算法 EdgeDTO */
function toEdgePayload(edge) {
  const payload = {
    from_no: edge.fromNo,
    to_no: edge.toNo,
    distance: Math.max(0.01, toNumber(edge.distance, 0.01)),
    bidirectional: edge.bidirectional !== false,
  }
  // base_time_min 为空时由算法服务按默认速度换算
  if (Number(edge.baseTimeMin) > 0) {
    payload.base_time_min = toNumber(edge.baseTimeMin)
  }
  return payload
}

/** 车辆模型 -> 算法 VehicleDTO */
function toVehiclePayload(vehicle) {
  return {
    vehicle_id: vehicle.vehicleId,
    max_load: Math.max(0.01, toNumber(vehicle.maxLoad, 100)),
    speed_km_per_min: Math.max(0.01, toNumber(vehicle.speedKmPerMin, 0.5)),
  }
}

/**
 * 构建配送规划请求（对应后端 /api/plan/run）。
 * @param {object} scenario 场景编辑器输出的完整场景
 */
export function buildPlanRequest({
  centerNo,
  nodes = [],
  edges = [],
  vehicles = [],
  algorithm = 'GA',
  environment = {},
  enablePrediction = true,
  gaGenerations = 60,
  saIterations = 200,
} = {}) {
  return {
    center_no: centerNo,
    nodes: nodes.map(toNodePayload),
    edges: edges.map(toEdgePayload),
    vehicles: vehicles.map(toVehiclePayload),
    algorithm,
    env_features: {
      hour_of_day: Math.min(23, Math.max(0, toInt(environment.hourOfDay, 10))),
      weather: environment.weather ?? 'SUNNY',
      is_weekend: Boolean(environment.isWeekend),
    },
    enable_prediction: Boolean(enablePrediction),
    ga_generations: Math.min(500, Math.max(10, toInt(gaGenerations, 60))),
    sa_iterations: Math.min(2000, Math.max(20, toInt(saIterations, 200))),
  }
}

/**
 * 构建最短路径搜索请求（对应后端 /api/plan/search）。
 * @param {{ nodes: object[], edges: object[], startNo: string, endNo: string, algorithm?: string }} input
 */
export function buildSearchRequest({ nodes = [], edges = [], startNo, endNo, algorithm = 'dijkstra' } = {}) {
  return {
    nodes: nodes.map(toNodePayload),
    edges: edges.map(toEdgePayload),
    start_no: startNo,
    end_no: endNo,
    algorithm,
  }
}
