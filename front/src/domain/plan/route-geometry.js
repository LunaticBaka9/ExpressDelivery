/**
 * 模块职责：把站点坐标、无向道路边与路线序列转换为 SVG 路线图模型（纯函数，含坐标投影）。
 */

function isValidPoint(site) {
  return (
    Number.isFinite(Number(site?.coordX)) &&
    Number.isFinite(Number(site?.coordY)) &&
    site?.coordX !== null &&
    site?.coordY !== null
  )
}

function projectPoints(points, { width, height, padding }) {
  if (points.length === 0) {
    return { projected: [], scale: 1, bounds: null }
  }

  const xs = points.map((point) => Number(point.coordX))
  const ys = points.map((point) => Number(point.coordY))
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
    x: offsetX + (Number(point.coordX) - minX) * scale,
    y: height - (offsetY + (Number(point.coordY) - minY) * scale),
  }))

  return { projected, scale, bounds: { minX, maxX, minY, maxY } }
}

/**
 * 构建路线图模型（含底层无向道路网络、车辆路径折线、以及可选的单条高亮搜索路径）。
 */
export function buildRouteMapModel({
  nodes = [],
  edges = [],
  routes = [],
  highlightPath = [],
  width = 760,
  height = 380,
  padding = 46,
} = {}) {
  const drawableSites = nodes.filter(isValidPoint)
  const { projected } = projectPoints(drawableSites, { width, height, padding })
  const pointMap = new Map(projected.map((point) => [point.siteNo, point]))

  // 底层纯双向无向路网连线（区分通车与封路状态）
  const roadLines = edges
    .map((edge) => {
      const p1 = pointMap.get(edge.fromNo)
      const p2 = pointMap.get(edge.toNo)
      if (!p1 || !p2) return null
      return {
        fromNo: edge.fromNo,
        toNo: edge.toNo,
        x1: p1.x,
        y1: p1.y,
        x2: p2.x,
        y2: p2.y,
        mx: (p1.x + p2.x) / 2,
        my: (p1.y + p2.y) / 2,
        distance: Number(edge.distance ?? 0),
        status: edge.status === 0 ? 0 : 1,
        roadLevel: edge.roadLevel || 'NORMAL',
      }
    })
    .filter(Boolean)

  // 规划车辆路线折线（使用包含中转节点的 fullPath）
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
        closed: points.length > 2 && points[0].siteNo === points[points.length - 1].siteNo,
      }
    })
    .filter(Boolean)

  // 可选的最短路径高亮折线（用于 PathSearchPanel 可视化多跳中转）
  let highlightPolyline = null
  const highlightSet = new Set(highlightPath)
  const startNo = highlightPath[0] ?? null
  const endNo = highlightPath.length > 1 ? highlightPath[highlightPath.length - 1] : null
  if (highlightPath.length >= 2) {
    const pts = highlightPath.map((siteNo) => pointMap.get(siteNo)).filter(Boolean)
    if (pts.length >= 2) {
      highlightPolyline = {
        path: pts.map((p, idx) => `${idx === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' '),
      }
    }
  }

  return {
    width,
    height,
    roadLines,
    sites: projected.map((point) => ({
      siteNo: point.siteNo,
      siteName: point.siteName,
      siteType: point.siteType,
      x: point.x,
      y: point.y,
      isCenter: point.siteType === 'CENTER',
      isStart: point.siteNo === startNo,
      isEnd: point.siteNo === endNo,
      isTransit: highlightSet.has(point.siteNo) && point.siteNo !== startNo && point.siteNo !== endNo,
    })),
    polylines,
    highlightPolyline,
  }
}
