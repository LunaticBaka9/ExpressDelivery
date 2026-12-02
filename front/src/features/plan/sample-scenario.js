/**
 * 模块职责：内置演示场景数据（一个配送中心 + 8 个配送点），用于后端无数据时快速体验规划。
 *
 * 使用方式：
 *   import { createSampleScenario } from '../features/plan/sample-scenario.js'
 *   scenarioEditor.applySample(createSampleScenario())
 *
 * 说明：
 *   - 坐标单位为模拟路网公里，原点为配送中心；
 *   - 时间窗使用“当日分钟数”，与算法服务字段一致；
 *   - 每次调用返回全新对象，避免页面修改污染静态数据。
 */

import { buildCompleteGraphEdges } from '../../domain/plan/edge-factory.js'
import { buildVehicles } from '../../domain/plan/vehicle-factory.js'

/** 示例站点：中心 A01 + 8 个不同方向的配送点 */
const SAMPLE_NODES = [
  {
    siteNo: 'A01',
    siteName: '中心仓库',
    siteType: 'CENTER',
    coordX: 0,
    coordY: 0,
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
    demand: 4,
    weight: 17,
    priority: 2,
    earliestMinute: 480,
    latestMinute: 810,
    serviceMin: 10,
  },
]

/**
 * 创建可直接编辑的示例场景。
 * @returns {{ centerNo: string, nodes: object[], edges: object[], vehicles: object[], environment: object, algorithm: string }}
 */
export function createSampleScenario() {
  const nodes = SAMPLE_NODES.map((node) => ({ ...node }))
  return {
    centerNo: 'A01',
    nodes,
    edges: buildCompleteGraphEdges(nodes, { speedKmPerMin: 0.5 }),
    vehicles: buildVehicles({ count: 3, maxLoad: 100, speedKmPerMin: 0.5 }),
    environment: { hourOfDay: 8, weather: 'RAINY', isWeekend: false },
    algorithm: 'GA',
  }
}
