/**
 * 模块职责：配送场景与最短路径请求的前置校验（纯函数，返回错误/警告列表）。
 *
 * 使用方式：
 *   const { valid, errors, warnings } = validateScenario(scenario)
 *   if (!valid) ElMessage.error(errors[0])
 *
 * 设计说明：
 *   - 前端校验只做“明显不可提交”的检查，最终可行性以算法服务 + 规则引擎结果为准；
 *   - errors 阻断请求，warnings 仅提示（例如总货重接近运力上限）；
 *   - 不依赖 Vue/网络，便于单元测试与复用（规划页、示例场景均可调用）。
 */

/** 边的所有端点是否都存在 */
function collectAdjacency(nodes, edges) {
  const adjacency = new Map(nodes.map((node) => [node.siteNo, new Set()]))
  for (const edge of edges) {
    if (!adjacency.has(edge.fromNo) || !adjacency.has(edge.toNo)) continue
    adjacency.get(edge.fromNo).add(edge.toNo)
    adjacency.get(edge.toNo).add(edge.fromNo)
  }
  return adjacency
}

/** 从配送中心出发做广度优先遍历，返回可达站点的集合 */
function collectReachable(adjacency, startNo) {
  const reachable = new Set([startNo])
  if (!adjacency.has(startNo)) return reachable
  const queue = [startNo]
  while (queue.length > 0) {
    const current = queue.shift()
    for (const next of adjacency.get(current) ?? []) {
      if (reachable.has(next)) continue
      reachable.add(next)
      queue.push(next)
    }
  }
  return reachable
}

/**
 * 校验配送规划场景。
 * @param {{ centerNo: string, nodes: object[], edges: object[], vehicles: object[] }} scenario
 * @returns {{ valid: boolean, errors: string[], warnings: string[] }}
 */
export function validateScenario(scenario = {}) {
  const errors = []
  const warnings = []
  const { centerNo, nodes = [], edges = [], vehicles = [] } = scenario

  if (!Array.isArray(nodes) || nodes.length === 0) {
    errors.push('场景为空，请先导入配送中心与商家，或加载示例场景。')
    return { valid: false, errors, warnings }
  }

  if (!centerNo) {
    errors.push('请选择配送中心。')
  }
  const center = nodes.find((node) => node.siteNo === centerNo)
  if (centerNo && !center) {
    errors.push('所选配送中心不在当前场景节点中。')
  }

  const deliveryNodes = nodes.filter((node) => node.siteNo !== centerNo)
  if (deliveryNodes.length === 0) {
    errors.push('场景中至少需要一个配送点。')
  }

  // 站点唯一性 / 重量 / 时间窗
  const seen = new Set()
  for (const node of nodes) {
    if (seen.has(node.siteNo)) {
      errors.push(`站点编号重复：${node.siteNo}。`)
    }
    seen.add(node.siteNo)

    if (Number(node.weight) < 0) {
      errors.push(`站点 ${node.siteNo} 的重量不能为负数。`)
    }
    if (Number(node.earliestMinute) > Number(node.latestMinute)) {
      errors.push(`站点 ${node.siteNo} 的最早到达时间晚于最晚时间。`)
    }
  }

  // 车辆 / 运力
  if (!Array.isArray(vehicles) || vehicles.length === 0) {
    errors.push('请至少配置一辆配送车辆。')
  }
  for (const vehicle of vehicles) {
    if (!(Number(vehicle.maxLoad) > 0)) {
      errors.push(`车辆 ${vehicle.vehicleId} 的最大载重必须大于 0。`)
    }
  }

  // 边校验
  const nodeNos = new Set(nodes.map((node) => node.siteNo))
  for (const edge of edges) {
    if (!nodeNos.has(edge.fromNo) || !nodeNos.has(edge.toNo)) {
      errors.push(`路段 ${edge.fromNo} → ${edge.toNo} 引用了不存在的站点。`)
      continue
    }
    if (!(Number(edge.distance) > 0)) {
      errors.push(`路段 ${edge.fromNo} → ${edge.toNo} 的距离必须大于 0。`)
    }
  }

  // 连通性：所有配送点必须与配送中心连通
  if (centerNo && center && deliveryNodes.length > 0) {
    const adjacency = collectAdjacency(nodes, edges)
    const reachable = collectReachable(adjacency, centerNo)
    const unreachable = deliveryNodes.filter((node) => !reachable.has(node.siteNo))
    if (unreachable.length > 0) {
      errors.push(
        `以下配送点与配送中心不连通：${unreachable.map((node) => node.siteName || node.siteNo).join('、')}。`,
      )
    }
  }

  // 运力提示（不阻断，让规则引擎给出正式判定）
  const totalWeight = deliveryNodes.reduce((sum, node) => sum + Math.max(0, Number(node.weight) || 0), 0)
  const totalCapacity = vehicles.reduce((sum, vehicle) => sum + Math.max(0, Number(vehicle.maxLoad) || 0), 0)
  if (totalCapacity > 0 && totalWeight > totalCapacity) {
    warnings.push(
      `配送总重 ${totalWeight.toFixed(1)} kg 超过车队总运力 ${totalCapacity.toFixed(1)} kg，可能出现超载违规。`,
    )
  }

  return { valid: errors.length === 0, errors, warnings }
}

/**
 * 校验最短路径搜索请求。
 * @param {{ nodes: object[], edges: object[], startNo: string, endNo: string }} input
 */
export function validateSearchInput({ nodes = [], edges = [], startNo, endNo } = {}) {
  const errors = []
  if (!startNo) errors.push('请选择起点。')
  if (!endNo) errors.push('请选择终点。')
  if (startNo && endNo && startNo === endNo) {
    errors.push('起点与终点不能相同。')
  }

  const nodeNos = new Set(nodes.map((node) => node.siteNo))
  if (startNo && !nodeNos.has(startNo)) errors.push('起点不在当前场景中。')
  if (endNo && !nodeNos.has(endNo)) errors.push('终点不在当前场景中。')

  if (nodes.length > 0 && edges.length === 0) {
    errors.push('当前场景没有可用路段，请先生成路网。')
  }

  return { valid: errors.length === 0, errors }
}
