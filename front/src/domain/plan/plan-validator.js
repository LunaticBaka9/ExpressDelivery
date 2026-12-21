/**
 * 模块职责：配送场景与最短路径请求的前置校验与无向图通车连通性分析（纯函数）。
 */

/** 旧场景缺少 demand 时按 1 兼容；显式传入 0 必须保留为零需求。 */
export function getNodeDemand(node) {
  const value = node?.demand
  if (value === null || value === undefined || value === '') {
    return node?.siteType === 'CENTER' ? 0 : 1
  }
  return Number(value)
}

/** 是否属于本次必须完成的配送任务；中心与零需求站点始终排除。 */
export function isDeliveryTask(node, centerNo) {
  return Boolean(node?.siteNo) && node.siteNo !== centerNo && getNodeDemand(node) > 0
}

/** 基于通车无向边（status !== 0）构建邻接表 */
function collectOpenAdjacency(nodes, edges) {
  const adjacency = new Map(nodes.map((node) => [node.siteNo, new Set()]))
  for (const edge of edges) {
    if (edge.status === 0) continue
    if (!adjacency.has(edge.fromNo) || !adjacency.has(edge.toNo) || edge.fromNo === edge.toNo) continue
    adjacency.get(edge.fromNo).add(edge.toNo)
    adjacency.get(edge.toNo).add(edge.fromNo)
  }
  return adjacency
}

/** 从指定顶点出发执行 BFS，返回可达站点集合 */
function collectReachable(adjacency, startNo) {
  const reachable = new Set()
  if (!startNo || !adjacency.has(startNo)) return reachable
  reachable.add(startNo)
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
 * 实时分析当前无向图路网通车与连通情况（供编辑器与提示展示）。
 */
export function analyzeUndirectedConnectivity(nodes = [], edges = [], centerNo = null) {
  const vertexCount = nodes.length
  const openEdgeCount = edges.filter((e) => e.status !== 0).length
  const closedEdgeCount = edges.filter((e) => e.status === 0).length
  if (vertexCount === 0) {
    return { vertexCount: 0, openEdgeCount, closedEdgeCount, connected: false, unreachableSites: [] }
  }
  const anchor = centerNo && nodes.some((n) => n.siteNo === centerNo) ? centerNo : nodes[0].siteNo
  const adjacency = collectOpenAdjacency(nodes, edges)
  const reachable = collectReachable(adjacency, anchor)
  const unreachableSites = nodes.filter((n) => !reachable.has(n.siteNo)).map((n) => n.siteNo)
  return {
    vertexCount,
    openEdgeCount,
    closedEdgeCount,
    connected: unreachableSites.length === 0,
    unreachableSites,
  }
}

/**
 * 校验配送规划场景。
 */
export function validateScenario(scenario = {}) {
  const errors = []
  const warnings = []
  const {
    centerNo,
    nodes = [],
    edges = [],
    maxCapacity = 100,
    vehicleSpeed = 0.5,
  } = scenario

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
  const deliveryTasks = deliveryNodes.filter((node) => isDeliveryTask(node, centerNo))
  if (deliveryNodes.length > 0 && deliveryTasks.length === 0) {
    errors.push('当前没有需要配送的站点')
  }

  const seen = new Set()
  for (const node of nodes) {
    if (seen.has(node.siteNo)) {
      errors.push(`站点编号重复：${node.siteNo}。`)
    }
    seen.add(node.siteNo)

    if (Number(node.weight) < 0) {
      errors.push(`站点 ${node.siteNo} 的重量不能为负数。`)
    }
    if (node.siteNo !== centerNo && (!Number.isInteger(getNodeDemand(node)) || getNodeDemand(node) < 0)) {
      errors.push(`站点 ${node.siteNo} 的需求件数必须为非负整数。`)
    }
    if (isDeliveryTask(node, centerNo) && Number(node.earliestMinute) > Number(node.latestMinute)) {
      errors.push(`站点 ${node.siteNo} 的最早到达时间晚于最晚时间。`)
    }
  }

  if (!(Number(maxCapacity) > 0)) {
    errors.push('车辆最大载重必须大于 0 kg。')
  }
  if (!(Number(vehicleSpeed) > 0)) {
    errors.push('平均行驶速度必须大于 0 km/min。')
  }

  const nodeNos = new Set(nodes.map((node) => node.siteNo))
  for (const edge of edges) {
    if (!nodeNos.has(edge.fromNo) || !nodeNos.has(edge.toNo)) {
      errors.push(`路段 ${edge.fromNo} <-> ${edge.toNo} 引用了不存在的站点。`)
      continue
    }
    if (edge.fromNo === edge.toNo) {
      errors.push(`路段 ${edge.fromNo} <-> ${edge.toNo} 不能指向自身。`)
    }
    if (!(Number(edge.distance) > 0)) {
      errors.push(`路段 ${edge.fromNo} <-> ${edge.toNo} 的距离必须大于 0。`)
    }
  }

  // 连通性检查：仅沿着通车道路（status !== 0）执行 BFS，封路会导致不连通提示
  if (centerNo && center && deliveryTasks.length > 0) {
    const adjacency = collectOpenAdjacency(nodes, edges)
    const reachable = collectReachable(adjacency, centerNo)
    const unreachable = deliveryTasks.filter((node) => !reachable.has(node.siteNo))
    if (unreachable.length > 0) {
      errors.push(
        `有配送需求的站点不可达：${unreachable
          .map((node) => node.siteName || node.siteNo)
          .join('、')}。`,
      )
    }
  }

  const cap = Number(maxCapacity) || 0
  const overweightStops = deliveryTasks.filter((node) => Number(node.weight) > cap && cap > 0)
  if (overweightStops.length > 0) {
    warnings.push(
      `以下站点单点货重超出单车最大载重 ${cap.toFixed(1)} kg：${overweightStops
        .map((node) => `${node.siteName || node.siteNo}(${Number(node.weight).toFixed(1)}kg)`)
        .join('、')}，将触发超载规则告警。`,
    )
  }

  const totalWeight = deliveryTasks.reduce((sum, node) => sum + Math.max(0, Number(node.weight) || 0), 0)
  if (cap > 0 && totalWeight > cap && overweightStops.length === 0) {
    const trips = Math.ceil(totalWeight / cap)
    warnings.push(
      `总货重 ${totalWeight.toFixed(1)} kg 超过单车上限 ${cap.toFixed(1)} kg，系统将自动拆分为约 ${trips} 趟路线规划。`,
    )
  }

  return { valid: errors.length === 0, errors, warnings }
}

/**
 * 校验最短路径搜索请求（允许存在封路边的图提交给算法服务，以演示封路绕行或不可达）。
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

  if (nodes.length > 1 && edges.length === 0) {
    errors.push('当前场景尚未建立道路连接，请先生成或添加无向道路。')
  }

  return { valid: errors.length === 0, errors }
}
