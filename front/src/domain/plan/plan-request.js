/**
 * 模块职责：把前端场景模型转换为算法服务的请求体（camelCase -> snake_case），纯函数。
 */

import { getNodeDemand, isDeliveryTask } from './plan-validator.js'

function toNumber(value, fallback = 0) {
  const num = Number(value)
  return Number.isFinite(num) ? num : fallback
}

function toInt(value, fallback = 0) {
  return Math.round(toNumber(value, fallback))
}

/** 站点模型 -> 算法 NodeDTO */
function toNodePayload(node) {
  const payload = {
    site_no: node.siteNo,
    site_name: node.siteName ?? node.siteNo,
    site_type: node.siteType ?? 'DELIVERY_POINT',
    coord_x: toNumber(node.coordX),
    coord_y: toNumber(node.coordY),
    coord_type: node.coordType ?? 'SIMULATED',
    demand: Math.max(0, toInt(getNodeDemand(node))),
    weight: Math.max(0, toNumber(node.weight)),
    priority: Math.min(3, Math.max(1, toInt(node.priority, 1))),
    earliest_minute: Math.max(0, toInt(node.earliestMinute)),
    latest_minute: Math.max(0, toInt(node.latestMinute, 1440)),
    service_min: Math.max(0, toNumber(node.serviceMin)),
  }
  if (node.longitude !== null && node.longitude !== undefined && Number.isFinite(Number(node.longitude))) {
    payload.longitude = Number(node.longitude)
  }
  if (node.latitude !== null && node.latitude !== undefined && Number.isFinite(Number(node.latitude))) {
    payload.latitude = Number(node.latitude)
  }
  return payload
}

/** 路段模型 -> 算法 EdgeDTO（纯双向无向图） */
function toEdgePayload(edge) {
  const payload = {
    from_no: edge.fromNo,
    to_no: edge.toNo,
    distance: Math.max(0.01, toNumber(edge.distance, 0.01)),
    status: edge.status === 0 ? 0 : 1,
    bidirectional: true,
    road_level: edge.roadLevel || 'NORMAL',
    traffic_factor: Number(edge.trafficFactor) > 0 ? toNumber(edge.trafficFactor, 1) : 1.0,
  }
  if (Number(edge.baseTimeMin) > 0) {
    payload.base_time_min = toNumber(edge.baseTimeMin)
  }
  if (Array.isArray(edge.geometry) && edge.geometry.length > 0) {
    payload.geometry = edge.geometry
  }
  return payload
}

export function buildPlanRequest({
  centerNo,
  nodes = [],
  edges = [],
  maxCapacity = 100,
  vehicleSpeed = 0.5,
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
    max_capacity: Math.max(0.01, toNumber(maxCapacity, 100)),
    vehicle_speed: Math.max(0.01, toNumber(vehicleSpeed, 0.5)),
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

export function buildSearchRequest({ nodes = [], edges = [], startNo, endNo, algorithm = 'dijkstra' } = {}) {
  return {
    nodes: nodes.map(toNodePayload),
    edges: edges.map(toEdgePayload),
    start_no: startNo,
    end_no: endNo,
    algorithm,
  }
}

export function buildConnectivityRequest({ nodes = [], edges = [], centerNo = null, traversal = 'bfs' } = {}) {
  return {
    nodes: nodes.map(toNodePayload),
    edges: edges.map(toEdgePayload),
    center_no: centerNo,
    traversal,
  }
}

/**
 * 构建车辆路线动态调整请求（临时插单、撤单、上下调序、互换）。
 */
export function buildRouteAdjustRequest({
  scenario = {},
  routes = [],
  targetVehicleId,
  operation,
  siteNo,
  anchorSiteNo = null,
} = {}) {
  const {
    centerNo,
    nodes = [],
    edges = [],
    maxCapacity = 100,
    vehicleSpeed = 0.5,
    environment = {},
    enablePrediction = true,
    algorithm = 'GA',
  } = scenario

  const nodeMap = new Map(nodes.map((node) => [node.siteNo, node]))

  return {
    center_no: centerNo,
    nodes: nodes.map(toNodePayload),
    edges: edges.map(toEdgePayload),
    max_capacity: Math.max(0.01, toNumber(maxCapacity, 100)),
    vehicle_speed: Math.max(0.01, toNumber(vehicleSpeed, 0.5)),
    routes: routes.map((route) => ({
      vehicle_id: route.vehicleId,
      // 旧结果中的零需求停靠点在调整时移除；完整 nodes/edges 仍原样传递以允许途经。
      stop_sequence: Array.isArray(route.stopSequence)
        ? route.stopSequence.filter((siteNo) => (
          siteNo === centerNo || isDeliveryTask(nodeMap.get(siteNo), centerNo)
        ))
        : [],
    })),
    target_vehicle_id: targetVehicleId,
    operation,
    site_no: siteNo,
    anchor_site_no: anchorSiteNo || null,
    env_features: {
      hour_of_day: Math.min(23, Math.max(0, toInt(environment.hourOfDay, 10))),
      weather: environment.weather ?? 'SUNNY',
      is_weekend: Boolean(environment.isWeekend),
    },
    enable_prediction: Boolean(enablePrediction),
    algorithm,
  }
}
