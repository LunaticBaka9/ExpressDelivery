/**
 * 模块职责：车辆模型工厂——根据配送中心运力参数生成算法请求所需的车辆列表（纯函数）。
 *
 * 使用方式：
 *   const vehicles = buildVehicles({ count: 3, maxLoad: 100, speedKmPerMin: 0.5 })
 *   const extra = createVehicle({ vehicleId: nextVehicleId(vehicles), maxLoad: 80 })
 *
 * 说明：载重、速度等业务默认值由调用方注入（来自 app-config 或配送中心实体），
 *      本模块不读取配置、不发请求。
 */

/** 车辆编号上限保护，避免异常配置生成过多车辆 */
const MAX_FLEET_SIZE = 6

/**
 * 批量生成车辆。
 * @param {{ count?: number, maxLoad?: number, speedKmPerMin?: number }} [options]
 */
export function buildVehicles({ count = 1, maxLoad = 100, speedKmPerMin = 0.5 } = {}) {
  const size = Math.min(MAX_FLEET_SIZE, Math.max(1, Math.round(Number(count) || 1)))
  const load = Number(maxLoad) > 0 ? Number(maxLoad) : 100
  const speed = Number(speedKmPerMin) > 0 ? Number(speedKmPerMin) : 0.5

  return Array.from({ length: size }, (_, index) => ({
    vehicleId: `V${index + 1}`,
    maxLoad: load,
    speedKmPerMin: speed,
  }))
}

/**
 * 创建单辆车。
 * @param {{ vehicleId?: string, maxLoad?: number, speedKmPerMin?: number }} [options]
 */
export function createVehicle({ vehicleId = 'V1', maxLoad = 100, speedKmPerMin = 0.5 } = {}) {
  const load = Number(maxLoad) > 0 ? Number(maxLoad) : 100
  const speed = Number(speedKmPerMin) > 0 ? Number(speedKmPerMin) : 0.5
  return { vehicleId, maxLoad: load, speedKmPerMin: speed }
}

/** 生成当前车队中未使用的最小车辆编号，避免新增车辆 ID 冲突 */
export function nextVehicleId(vehicles = []) {
  const used = new Set(vehicles.map((vehicle) => vehicle.vehicleId))
  for (let index = 1; index <= MAX_FLEET_SIZE + 1; index += 1) {
    const candidate = `V${index}`
    if (!used.has(candidate)) return candidate
  }
  return `V${vehicles.length + 1}`
}
