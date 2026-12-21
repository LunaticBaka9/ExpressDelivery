/**
 * 数据结构分析页的纯图计算。输入全部来自现有配送中心、商家和道路实体，
 * 不生成业务副本；邻接表仅作为当前真实路网的遍历视图。
 */

function traverse(adjacency, startNo, mode) {
  if (!startNo || !adjacency.has(startNo)) return []
  const pending = [startNo]
  const visited = new Set()
  const result = []
  let head = 0

  while (mode === 'bfs' ? head < pending.length : pending.length > 0) {
    // BFS 使用队头下标出队，DFS 使用栈顶出栈，均不重复访问站点。
    const current = mode === 'bfs' ? pending[head++] : pending.pop()
    if (visited.has(current)) continue
    visited.add(current)
    result.push(current)
    const neighbors = adjacency.get(current) ?? []
    // DFS 逆序压栈后仍按邻接表正序访问，便于课堂复现。
    const ordered = mode === 'dfs' ? [...neighbors].reverse() : neighbors
    for (const next of ordered) {
      if (!visited.has(next)) pending.push(next)
    }
  }
  return result
}

export function buildGraphAnalysis(nodes = [], edges = [], startNo = '') {
  const nodeMap = new Map()
  for (const node of Array.isArray(nodes) ? nodes : []) {
    if (node?.siteNo && !nodeMap.has(node.siteNo)) nodeMap.set(node.siteNo, node)
  }

  const adjacency = new Map([...nodeMap.keys()].map((siteNo) => [siteNo, []]))
  let openEdgeCount = 0
  let closedEdgeCount = 0
  for (const edge of Array.isArray(edges) ? edges : []) {
    if (edge?.status === 0) {
      closedEdgeCount += 1
      continue
    }
    if (!nodeMap.has(edge?.fromNo) || !nodeMap.has(edge?.toNo) || edge.fromNo === edge.toNo) continue
    openEdgeCount += 1
    adjacency.get(edge.fromNo).push(edge.toNo)
    adjacency.get(edge.toNo).push(edge.fromNo)
  }
  for (const neighbors of adjacency.values()) neighbors.sort((a, b) => a.localeCompare(b))

  const effectiveStart = adjacency.has(startNo) ? startNo : (nodeMap.keys().next().value ?? '')
  const bfs = traverse(adjacency, effectiveStart, 'bfs')
  const dfs = traverse(adjacency, effectiveStart, 'dfs')
  const reachable = new Set(bfs)
  const isolatedSites = [...adjacency].filter(([, neighbors]) => neighbors.length === 0).map(([siteNo]) => siteNo)
  const unreachableSites = [...nodeMap.keys()].filter((siteNo) => !reachable.has(siteNo))

  return {
    startNo: effectiveStart,
    adjacencyRows: [...adjacency].map(([siteNo, neighbors]) => ({ siteNo, neighbors })),
    bfs,
    dfs,
    isolatedSites,
    unreachableSites,
    openEdgeCount,
    closedEdgeCount,
    connected: nodeMap.size > 0 && unreachableSites.length === 0,
  }
}
