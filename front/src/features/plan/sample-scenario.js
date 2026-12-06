/**
 * 模块职责：内置演示场景数据（1 个配送中心 + 8 个配送点 + 稀疏双向无向道路网络）。
 *
 * 说明：
 *   - 道路严格采用纯双向无向稀疏图建模，而非“所有节点两两直连”的完全图；
 *   - 例如从中心 A01 到亦庄站 D02、望京站 B02、学院路站 C02 等必须经由中转节点到达，
 *     可直观验证 Dijkstra / A* 沿无向邻接矩阵的多跳搜索及封路绕行效果。
 */

import { computeEuclideanDistance, createRoadEdge } from '../../domain/plan/edge-factory.js'
import { buildVehicles } from '../../domain/plan/vehicle-factory.js'

const SAMPLE_NODES = [
  {
    siteNo: 'A01',
    siteName: '中心仓库',
    siteType: 'CENTER',
    coordX: 0,
    coordY: 0,
    coordType: 'SIMULATED',
    demand: 0,
    weight: 0,
    priority: 1,
    earliestMinute: 0,
    latestMinute: 1440,
    serviceMin: 0,
  },
  {
    siteNo: 'B01',
    siteName: '北苑站',
    siteType: 'DELIVERY_POINT',
    coordX: 4,
    coordY: 6,
    coordType: 'SIMULATED',
    demand: 3,
    weight: 18,
    priority: 3,
    earliestMinute: 480,
    latestMinute: 660,
    serviceMin: 10,
  },
  {
    siteNo: 'B02',
    siteName: '望京站',
    siteType: 'DELIVERY_POINT',
    coordX: 7,
    coordY: 9,
    coordType: 'SIMULATED',
    demand: 5,
    weight: 22,
    priority: 2,
    earliestMinute: 480,
    latestMinute: 720,
    serviceMin: 12,
  },
  {
    siteNo: 'C01',
    siteName: '西单站',
    siteType: 'DELIVERY_POINT',
    coordX: -3,
    coordY: -2,
    coordType: 'SIMULATED',
    demand: 2,
    weight: 16,
    priority: 1,
    earliestMinute: 480,
    latestMinute: 840,
    serviceMin: 8,
  },
  {
    siteNo: 'C02',
    siteName: '学院路站',
    siteType: 'DELIVERY_POINT',
    coordX: -6,
    coordY: 3,
    coordType: 'SIMULATED',
    demand: 4,
    weight: 20,
    priority: 2,
    earliestMinute: 480,
    latestMinute: 780,
    serviceMin: 10,
  },
  {
    siteNo: 'D01',
    siteName: '国贸站',
    siteType: 'DELIVERY_POINT',
    coordX: 8,
    coordY: -4,
    coordType: 'SIMULATED',
    demand: 6,
    weight: 24,
    priority: 3,
    earliestMinute: 480,
    latestMinute: 690,
    serviceMin: 15,
  },
  {
    siteNo: 'D02',
    siteName: '亦庄站',
    siteType: 'DELIVERY_POINT',
    coordX: 12,
    coordY: 1,
    coordType: 'SIMULATED',
    demand: 3,
    weight: 14,
    priority: 1,
    earliestMinute: 480,
    latestMinute: 900,
    serviceMin: 10,
  },
  {
    siteNo: 'E01',
    siteName: '南苑站',
    siteType: 'DELIVERY_POINT',
    coordX: 2,
    coordY: -6,
    coordType: 'SIMULATED',
    demand: 2,
    weight: 19,
    priority: 1,
    earliestMinute: 480,
    latestMinute: 840,
    serviceMin: 8,
  },
  {
    siteNo: 'E02',
    siteName: '通州站',
    siteType: 'DELIVERY_POINT',
    coordX: 10,
    coordY: 6,
    coordType: 'SIMULATED',
    demand: 4,
    weight: 17,
    priority: 2,
    earliestMinute: 480,
    latestMinute: 810,
    serviceMin: 10,
  },
]

/** 稀疏双向无向道路骨干（13 条道路，保留环路且非完全图） */
const SAMPLE_ROAD_LINKS = [
  { fromNo: 'A01', toNo: 'B01', roadLevel: 'ARTERIAL', status: 1 },
  { fromNo: 'A01', toNo: 'C01', roadLevel: 'ARTERIAL', status: 1 },
  { fromNo: 'A01', toNo: 'E01', roadLevel: 'ARTERIAL', status: 1 },
  { fromNo: 'B01', toNo: 'B02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'B01', toNo: 'C02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'B01', toNo: 'D01', roadLevel: 'ARTERIAL', status: 1 },
  { fromNo: 'B02', toNo: 'E02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'C01', toNo: 'C02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'C01', toNo: 'E01', roadLevel: 'LOCAL', status: 1 },
  { fromNo: 'D01', toNo: 'E01', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'D01', toNo: 'D02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'D01', toNo: 'E02', roadLevel: 'SECONDARY', status: 1 },
  { fromNo: 'D02', toNo: 'E02', roadLevel: 'LOCAL', status: 1 },
]

function buildSampleRoads(nodes) {
  const nodeMap = new Map(nodes.map((n) => [n.siteNo, n]))
  return SAMPLE_ROAD_LINKS.map((link) => {
    const from = nodeMap.get(link.fromNo)
    const to = nodeMap.get(link.toNo)
    const distance = computeEuclideanDistance(from, to)
    return createRoadEdge({
      fromNo: link.fromNo,
      toNo: link.toNo,
      distance,
      status: link.status,
      roadLevel: link.roadLevel,
      speedKmPerMin: 0.5,
    })
  })
}

export function createSampleScenario() {
  const nodes = SAMPLE_NODES.map((node) => ({ ...node }))
  return {
    centerNo: 'A01',
    nodes,
    edges: buildSampleRoads(nodes),
    vehicles: buildVehicles({ count: 3, maxLoad: 100, speedKmPerMin: 0.5 }),
    environment: { hourOfDay: 8, weather: 'RAINY', isWeekend: false },
    algorithm: 'GA',
  }
}
