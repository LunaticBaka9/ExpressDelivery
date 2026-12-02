/**
 * 模块职责：把站点坐标与路线序列转换为 SVG 路线图模型（纯函数，含坐标投影）。
 *
 * 使用方式：
 *   const map = buildRouteMapModel({ nodes, routes, width: 760, height: 380 })
 *   // map.sites / map.polylines / map.width / map.height 直接交给 <RouteMap :map="map" />
 *
 * 坐标约定：
 *   - 输入坐标是模拟路网的平面坐标（x 向东、y 向北）；
 *   - 输出做等比缩放并翻转 y 轴以适配 SVG 画布（SVG y 向下）。
 *
 * 说明：只计算几何，不关心配色与标签样式（由 RouteMap 组件决定）。
 */

/** 判断坐标有效 */
function isValidPoint(site) {
  return (
    Number.isFinite(Number(site?.coordX)) &&
    Number.isFinite(Number(site?.coordY)) &&
    site?.coordX !== null &&
    site?.coordY !== null
  )
}

/** 等比投影到画布，y 轴翻转 */
function projectPoints(points, { width, height, padding }) {
  if (points.length === 0) {
    return { projected: [], scale: 1, bounds: null }
  }

  const xs = points.map((point) => point.coordX)
  const ys = points.map((point) => point.coordY)
  const minX = Math.min(...xs)
  const maxX = Math.max(...xs)
  const minY = Math.min(...ys)
  const maxY = Math.max(...ys)
  const spanX = Math.max(maxX - minX, 1e-6)
  const spanY = Math.max(maxY - minY, 1e-6)
  const scale = Math.min((width - padding * 2) / spanX, (height - padding * 2) / spanY)
  const offsetX = (width - spanX * scale) / 2
  const offsetY = (height - spanY * scale) / 2

  const projected = points.map((point) => ({
    ...point,
    x: offsetX + (point.coordX - minX) * scale,
    // 翻转 y 轴：路网坐标“北上”，SVG 坐标“向下”
    y: height - (offsetY + (point.coordY - minY) * scale),
  }))

  return { projected, scale, bounds: { minX, maxX, minY, maxY } }
}

/**
 * 构建路线图模型。
 * @param {{ nodes?: object[], routes?: object[], width?: number, height?: number, padding?: number }} input
 */
export function buildRouteMapModel({
  nodes = [],
  routes = [],
  width = 760,
  height = 380,
  padding = 46,
} = {}) {
  const drawableSites = nodes.filter(isValidPoint)
  const { projected } = projectPoints(drawableSites, { width, height, padding })

  // siteNo -> 投影坐标，供路线折线引用
  const pointMap = new Map(projected.map((point) => [point.siteNo, point]))

  const polylines = routes
    .map((route) => {
      const orderedNos = route.fullPath?.length ? route.fullPath : route.stopSequence ?? []
      const points = orderedNos
        .map((siteNo) => pointMap.get(siteNo))
        .filter(Boolean)
        .map((point) => ({ siteNo: point.siteNo, siteName: point.siteName, x: point.x, y: point.y }))

      if (points.length === 0) return null
      const path = points.map((point, index) => `${index === 0 ? 'M' : 'L'}${point.x.toFixed(1)},${point.y.toFixed(1)}`).join(' ')

      return {
        vehicleId: route.vehicleId,
        points,
        path,
        // 回到中心说明是闭环路线
        closed: points.length > 2 && points[0].siteNo === points[points.length - 1].siteNo,
      }
    })
    .filter(Boolean)

  return {
    width,
    height,
    sites: projected.map((point) => ({
      siteNo: point.siteNo,
      siteName: point.siteName,
      siteType: point.siteType,
      x: point.x,
      y: point.y,
      isCenter: point.siteType === 'CENTER',
    })),
    polylines,
  }
}
