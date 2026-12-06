/**
 * 模块职责：把业务实体（配送中心 / 商家）转换为算法服务需要的站点模型（纯函数）。
 *
 * 使用方式：
 *   const centerSite = createCenterSite(center)
 *   const merchantSite = createMerchantSite(merchant, { defaultWeight: 20, serviceMin: 10 })
 *
 * 业务规则：
 *   - 配送中心：类型 CENTER、无重量、时间窗全天；
 *   - 商家：类型 DELIVERY_POINT，优先级直接继承 priorityLevel，
 *     时间窗由营业时间段 '08:00-21:00' 转换为“当日分钟数”；
 *   - 站点编号：中心优先使用 code，商家使用 `M{id}`，保证边引用稳定。
 *
 * 依赖：只依赖纯工具 parseBusinessHours，无网络/Vue 依赖。
 */

import { parseBusinessHours } from '../../utils/time.js'

/** 安全数值转换 */
function toNumber(value, fallback = 0) {
  const num = Number(value)
  return Number.isFinite(num) ? num : fallback
}

/** 判断实体是否具备可用于路网计算的坐标 */
export function hasCoordinate(entity) {
  return (
    entity != null &&
    entity.coordX !== null &&
    entity.coordX !== undefined &&
    entity.coordY !== null &&
    entity.coordY !== undefined &&
    Number.isFinite(Number(entity.coordX)) &&
    Number.isFinite(Number(entity.coordY))
  )
}

/**
 * 配送中心 -> 站点模型。
 * @param {object} center 配送中心实体
 */
export function createCenterSite(center) {
  const code = String(center?.code ?? '').trim()
  return {
    siteNo: code || `DC${center?.id ?? ''}`,
    siteName: center?.name || '配送中心',
    siteType: 'CENTER',
    coordX: toNumber(center?.coordX),
    coordY: toNumber(center?.coordY),
    longitude: center?.longitude ?? null,
    latitude: center?.latitude ?? null,
    coordType: center?.coordType || 'SIMULATED',
    demand: 0,
    weight: 0,
    priority: 1,
    earliestMinute: 0,
    latestMinute: 1440,
    serviceMin: 0,
  }
}

/**
 * 商家 -> 配送站点模型。
 * @param {object} merchant 商家实体
 * @param {{ defaultWeight?: number, serviceMin?: number }} [options] 业务默认参数（由调用方注入）
 */
export function createMerchantSite(merchant, { defaultWeight = 20, serviceMin = 10 } = {}) {
  const { start, end } = parseBusinessHours(merchant?.businessHours)
  const priority = Math.min(3, Math.max(1, Math.round(toNumber(merchant?.priorityLevel, 1))))

  // 营业结束时间缺失或早于开始时间时，视为当天 24:00 前可送达
  const latestMinute = end > start ? end : 1440

  return {
    siteNo: `M${merchant?.id ?? ''}`,
    siteName: merchant?.name || '配送点',
    siteType: 'DELIVERY_POINT',
    coordX: toNumber(merchant?.coordX),
    coordY: toNumber(merchant?.coordY),
    longitude: merchant?.longitude ?? null,
    latitude: merchant?.latitude ?? null,
    coordType: merchant?.coordType || 'SIMULATED',
    demand: 1,
    weight: Math.max(0, toNumber(defaultWeight, 20)),
    priority,
    earliestMinute: start,
    latestMinute,
    serviceMin: Math.max(0, toNumber(serviceMin, 10)),
  }
}
