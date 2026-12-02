/**
 * 模块职责：根据站点坐标生成模拟路网边（纯函数）。
 *
 * 使用方式：
 *   const edges = buildCompleteGraphEdges(nodes, { speedKmPerMin: 0.5 })
 *   // 生成全连接无向图，distance 为欧氏距离（km），baseTimeMin 由速度换算
 *
 * 设计说明：
 *   - “小规模配送”默认使用全连接图，保证任意两站可达，便于对比 GA/SA/贪心；
 *   - 距离/时间为 0 的重复坐标会被跳过（算法要求 edge.distance > 0）；
 *   - 速度参数由调用方注入，避免在领域层硬编码业务配置。
 */

/** 保留两位小数 */
function round2(value) {
  return Math.round(value * 100) / 100
}

/**
 * 生成全连接路网。
 * @param {Array<{ siteNo: string, coordX: number, coordY: number }>} sites 站点列表（第一个通常是配送中心）
 * @param {{ bidirectional?: boolean, speedKmPerMin?: number }} [options]
 * @returns {Array<{ fromNo: string, toNo: string, distance: number, baseTimeMin: number, bidirectional: boolean }>}
 */
export function buildCompleteGraphEdges(sites, { bidirectional = true, speedKmPerMin = 0.5 } = {}) {
  const edges = []
  const speed = Number(speedKmPerMin) > 0 ? Number(speedKmPerMin) : 0.5

  for (let i = 0; i < sites.length; i += 1) {
    for (let j = i + 1; j < sites.length; j += 1) {
      const from = sites[i]
      const to = sites[j]
      const distance = round2(
        Math.hypot(Number(to.coordX) - Number(from.coordX), Number(to.coordY) - Number(from.coordY)),
      )
      // 同坐标站点无法形成有效路段，跳过避免算法按 0 距离计算
      if (distance <= 0) continue

      edges.push({
        fromNo: from.siteNo,
        toNo: to.siteNo,
        distance,
        baseTimeMin: round2(distance / speed),
        bidirectional: Boolean(bidirectional),
      })
    }
  }

  return edges
}
