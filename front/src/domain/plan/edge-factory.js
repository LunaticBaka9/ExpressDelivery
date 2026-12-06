/**
 * 模块职责：生成纯双向无向稀疏路网边（纯函数）。
 *
 * 设计说明：
 *   - 严格避免把模拟坐标硬编码成“所有节点两两直连”的完全图，确保最短路径搜索与多跳中转有真实意义；
 *   - 采用“Prim 最小生成树（保证全图连通） + 适量最近邻环路边（提供多条可选路径）”构建稀疏无向图；
 *   - 每条道路统一为纯双向无向道路，支持通车状态（1-通车、0-封路）与真实道路扩展字段。
 */

function round2(value) {
  return Math.round(value * 100) / 100
}

/** 计算两站点之间的平面欧氏距离（km） */
export function computeEuclideanDistance(from, to) {
  return round2(
    Math.hypot(Number(to?.coordX ?? 0) - Number(from?.coordX ?? 0), Number(to?.coordY ?? 0) - Number(from?.coordY ?? 0)),
  )
}

/** 预留：基于 WGS84/GCJ02 经纬度的 Haversine 球面距离（km） */
export function computeHaversineDistanceKm(lat1, lon1, lat2, lon2) {
  const toRad = (deg) => (Number(deg) * Math.PI) / 180
  const r = 6371
  const dLat = toRad(lat2 - lat1)
  const dLon = toRad(lon2 - lon1)
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2
  return round2(2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)))
}

/** 构造一条标准双向无向道路对象 */
export function createRoadEdge({
  id = null,
  fromNo,
  toNo,
  distance,
  baseTimeMin = null,
  status = 1,
  speedKmPerMin = 0.5,
  roadLevel = 'NORMAL',
  trafficFactor = 1.0,
  geometry = null,
} = {}) {
  const safeDist = Math.max(0.01, round2(Number(distance) || 0.01))
  const speed = Number(speedKmPerMin) > 0 ? Number(speedKmPerMin) : 0.5
  const safeTime = Number(baseTimeMin) > 0 ? round2(Number(baseTimeMin)) : round2(safeDist / speed)
  const [a, b] = String(fromNo) <= String(toNo) ? [fromNo, toNo] : [toNo, fromNo]

  return {
    id,
    fromNo: a,
    toNo: b,
    distance: safeDist,
    baseTimeMin: safeTime,
    status: status === 0 ? 0 : 1,
    bidirectional: true,
    roadLevel: roadLevel || 'NORMAL',
    trafficFactor: Number(trafficFactor) > 0 ? Number(trafficFactor) : 1.0,
    geometry: Array.isArray(geometry) ? geometry : null,
  }
}

/** 无向边唯一键 */
export function undirectedEdgeKey(fromNo, toNo) {
  return String(fromNo) <= String(toNo) ? `${fromNo}::${toNo}` : `${toNo}::${fromNo}`
}

/**
 * 基于站点坐标生成稀疏连通无向路网（非全连接）。
 * @param {Array<{ siteNo: string, coordX: number, coordY: number }>} sites
 * @param {{ speedKmPerMin?: number }} [options]
 */
export function buildSparseRoadNetworkEdges(sites = [], { speedKmPerMin = 0.5 } = {}) {
  const n = sites.length
  if (n < 2) return []

  const edges = []
  const usedKeys = new Set()

  const addPair = (i, j, roadLevel = 'SECONDARY') => {
    const u = sites[i]
    const v = sites[j]
    if (!u?.siteNo || !v?.siteNo || u.siteNo === v.siteNo) return false
    const key = undirectedEdgeKey(u.siteNo, v.siteNo)
    if (usedKeys.has(key)) return false
    const dist = computeEuclideanDistance(u, v)
    if (dist <= 0) return false
    usedKeys.add(key)
    edges.push(
      createRoadEdge({
        fromNo: u.siteNo,
        toNo: v.siteNo,
        distance: dist,
        speedKmPerMin,
        status: 1,
        roadLevel,
      }),
    )
    return true
  }

  // 第 1 步：Prim 最小生成树（V - 1 条骨干边），严格保证连通但不冗余
  const inTree = new Array(n).fill(false)
  inTree[0] = true
  for (let step = 1; step < n; step += 1) {
    let bestI = -1
    let bestJ = -1
    let bestDist = Infinity
    for (let i = 0; i < n; i += 1) {
      if (!inTree[i]) continue
      for (let j = 0; j < n; j += 1) {
        if (inTree[j]) continue
        const d = computeEuclideanDistance(sites[i], sites[j])
        const dist = d > 0 ? d : 0.1
        if (dist < bestDist) {
          bestDist = dist
          bestI = i
          bestJ = j
        }
      }
    }
    if (bestI !== -1 && bestJ !== -1) {
      inTree[bestJ] = true
      addPair(bestI, bestJ, bestI === 0 ? 'ARTERIAL' : 'SECONDARY')
    }
  }

  // 第 2 步：若顶点数 >= 4，按最近邻补充少量环路边（约 0.45 * V 条），保证备选路径存在且绝不退化为完全图
  if (n >= 4) {
    const maxTotalEdges = Math.min(Math.floor((n * (n - 1)) / 2) - 1, Math.max(n, Math.round(n * 1.45)))
    const candidates = []
    for (let i = 0; i < n; i += 1) {
      for (let j = i + 1; j < n; j += 1) {
        const key = undirectedEdgeKey(sites[i].siteNo, sites[j].siteNo)
        if (usedKeys.has(key)) continue
        const d = computeEuclideanDistance(sites[i], sites[j])
        if (d > 0) {
          candidates.push({ i, j, d })
        }
      }
    }
    candidates.sort((a, b) => a.d - b.d)
    for (const item of candidates) {
      if (edges.length >= maxTotalEdges) break
      addPair(item.i, item.j, 'LOCAL')
    }
  }

  return edges
}
