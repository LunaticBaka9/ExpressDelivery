<script setup>
import { computed } from 'vue'
import { useAlgorithmReplay } from '../composables/use-algorithm-replay.js'
import { undirectedEdgeKey } from '../domain/plan/edge-factory.js'
import RoadTopologyPreview from '../components/plan/RoadTopologyPreview.vue'
import HistoryPlot from '../components/analysis/HistoryPlot.vue'
import GenerationDetail from '../components/analysis/GenerationDetail.vue'
import ComparisonPanel from '../components/analysis/ComparisonPanel.vue'

const tabs = {
  dijkstra: 'Dijkstra 最短路径',
  ga: 'GA 遗传算法',
  sa: 'SA 模拟退火算法',
  compare: '算法性能对比',
}
const {
  mode,
  dataset,
  last,
  plan,
  data,
  busy,
  step,
  speed,
  playing,
  generations,
  iterations,
  start,
  end,
  sites,
  frames,
  limit,
  frame: f,
  pause,
  seek,
  play,
  run,
} = useAlgorithmReplay()
const nodes = computed(() =>
  data.value.nodes.map((n) => ({
    siteNo: n.site_no,
    siteName: n.site_name,
    siteType: n.site_type,
    coordX: n.coord_x,
    coordY: n.coord_y,
  })),
)
const edges = computed(() =>
  data.value.edges.map((e) => ({ fromNo: e.from_no, toNo: e.to_no, distance: e.distance, status: e.status })),
)
const paths = computed(() =>
  mode.value === 'dijkstra'
    ? [f.value.path ?? []]
    : data.value.paths[step.value === limit.value ? f.value.route : (f.value.currentRoute ?? f.value.route)],
)
const replay = computed(() => {
  const colors = new Map()
  const roads = new Set()
  const frame = f.value
  frame.visited?.forEach((visited, i) =>
    colors.set(
      sites.value[i],
      i === frame.u ? '#ea850d' : visited ? '#06986b' : frame.dist[i] != null ? '#2675dc' : '#94a3b8',
    ),
  )
  for (const path of paths.value)
    path.forEach((id, i) => {
      colors.set(id, '#dc2626')
      if (i) roads.add(undirectedEdgeKey(path[i - 1], id))
    })
  return { colors, roads }
})
const nextWorse = computed(() =>
  frames.value.findIndex((v, i) => i > step.value && v.delta > 0 && v.accepted),
)
const nextBest = computed(() => frames.value.findIndex((v, i) => i > step.value && v.improved))
const decision = computed(() =>
  f.value.delta === 0
    ? '接受等价解'
    : f.value.delta < 0
      ? '接受更优解'
      : f.value.accepted
        ? '概率接受劣解'
        : '拒绝劣解',
)
const costSeries = computed(() => {
  const series = [{ name: '历史最优代价', values: frames.value.map((v) => v.bestCost) }]
  if (mode.value === 'sa') series.push({ name: '决策后代价', values: frames.value.map((v) => v.after) })
  return series
})
const heat = computed(() => [{ name: '温度', values: frames.value.map((v) => v.temperature) }])
function exportData() {
  const snapshot = {
    mode: mode.value,
    source: dataset.value,
    generations: generations.value,
    iterations: iterations.value,
    start: start.value,
    end: end.value,
    plan: plan.value,
    result: data.value,
  }
  const href = URL.createObjectURL(new Blob([JSON.stringify(snapshot)], { type: 'application/json' }))
  const a = document.createElement('a')
  a.href = href
  a.download = mode.value + '-experiment.json'
  a.click()
  setTimeout(() => URL.revokeObjectURL(href), 1000)
}
const fmt = (n) => (n == null ? '∞' : Number(n.toFixed(5)))
const order = (seq) => seq.join(' → ')
const operation = computed(() => {
  const v = f.value
  if (mode.value === 'sa') {
    if (v.delta < 0) return 'ΔE < 0  ⇒  current = candidate'
    return v.accepted ? 'r < exp(−ΔE / T)  ⇒  current = candidate' : 'r ≥ exp(−ΔE / T)  ⇒  keep(current)'
  }
  if (mode.value === 'ga') {
    return step.value === 0
      ? 'population[0] = greedy(tasks)'
      : v.bestCost < frames.value[step.value - 1].bestCost
        ? 'best = ranked[0]'
        : 'elites = ranked[:6]'
  }
  return (
    {
      初始化: 'dist[start] = 0',
      确定最短距离: 'u = popMin(queue); visited[u] = true',
      跳过过期队项: 'if visited[u]: continue',
      回溯路径: 'path.prepend(u); u = parent[u]',
      更新距离和前驱: 'dist[v] = dist[u] + w; parent[v] = u',
      保留原距离: 'if candidate ≥ dist[v]: continue',
    }[v.event] ?? 'return unreachable'
  )
})
const log = computed(() => {
  const v = f.value
  if (mode.value === 'ga')
    return (
      '本代最优 ' +
      fmt(v.population[0][1]) +
      ' · 历史最优 ' +
      fmt(v.bestCost) +
      ' · 精英保留，随机抽取两名精英交叉'
    )
  if (mode.value === 'sa')
    return (
      decision.value +
      ' · 当前代价 ' +
      fmt(v.after) +
      ' · 历史最优 ' +
      fmt(v.bestCost) +
      (v.improved ? '（已刷新）' : '')
    )
  if (v.v == null) return v.event + ' · ' + sites.value[v.u]
  return (
    sites.value[v.u] +
    ' → ' +
    sites.value[v.v] +
    '　' +
    fmt(v.dist[v.u]) +
    ' + ' +
    v.weight +
    ' = ' +
    fmt(v.candidate) +
    (v.old == null || v.candidate < v.old ? ' < ' : ' ≥ ') +
    fmt(v.old) +
    '　' +
    v.event
  )
})
</script>
<template>
  <el-card shadow="never" class="analysis">
    <el-tabs v-model="mode"
      ><el-tab-pane v-for="(title, id) in tabs" :key="id" :label="title" :name="id" :disabled="busy"
    /></el-tabs>
    <div class="row">
      <el-select v-model="dataset" :disabled="busy" style="width: 172px">
        <el-option value="class" label="课堂演示数据" /><el-option value="system" label="系统站点与道路" />
        <el-option value="last" label="最近规划场景" :disabled="!last" />
      </el-select>
      <template v-if="mode === 'dijkstra'">
        起点
        <el-select v-model="start" :disabled="busy" style="width: 112px"
          ><el-option v-for="s in sites" :key="s" :value="s"
        /></el-select>
        终点
        <el-select v-model="end" :disabled="busy" style="width: 112px"
          ><el-option v-for="s in sites" :key="s" :value="s"
        /></el-select>
      </template>
      <template v-if="['ga', 'compare'].includes(mode)"
        >GA 代数 <el-input-number v-model="generations" :disabled="busy" :min="10" :max="80" :precision="0"
      /></template>
      <template v-if="['sa', 'compare'].includes(mode)"
        >SA 迭代 <el-input-number v-model="iterations" :disabled="busy" :min="20" :max="500" :precision="0"
      /></template>
      <el-button type="primary" :loading="busy" @click="run">{{
        mode === 'compare' ? '运行对比' : '初始化'
      }}</el-button>
      <el-button v-if="data" @click="exportData">导出实验数据</el-button>
      <small v-if="plan"
        >{{ sites.length }} 站 · {{ plan.max_capacity }} kg · {{ plan.vehicle_speed }} km/min</small
      >
    </div>
    <div v-if="mode !== 'compare'" class="row">
      <el-button-group>
        <el-button :disabled="!step" @click="seek(step - 1)">上一步</el-button>
        <el-button :disabled="step >= limit" @click="seek(step + 1)">下一步</el-button>
        <el-button type="primary" plain :disabled="step >= limit" @click="playing ? pause() : play()">{{
          playing ? '暂停' : '自动播放'
        }}</el-button>
        <el-button :disabled="!data" @click="seek(0)">重置</el-button>
        <el-button :disabled="!data" @click="seek(limit)">直接显示结果</el-button>
      </el-button-group>
      <el-select v-model="speed" style="width: 90px"
        ><el-option v-for="s in [0.5, 1, 2, 4, 8]" :key="s" :value="s" :label="s + '×'"
      /></el-select>
      <template v-if="mode === 'sa' && f">
        <span :title="nextWorse < 0 ? '后续没有接受劣解的步骤' : ''"
          ><el-button :disabled="nextWorse < 0" @click="seek(nextWorse)">下一次接受劣解</el-button></span
        >
        <span :title="nextBest < 0 ? '后续没有刷新历史最优的步骤' : ''"
          ><el-button :disabled="nextBest < 0" @click="seek(nextBest)">下一次刷新历史最优</el-button></span
        >
      </template>
    </div>
    <el-empty
      v-if="!data"
      :image-size="90"
      :description="
        busy
          ? '正在读取与计算…'
          : dataset === 'class'
            ? mode === 'dijkstra'
              ? '四站五路 · 点击初始化查看松弛过程'
              : '八个配送任务 · 一个中转站 · 单车载重 70 kg'
            : '只读演示 · 如需自定义需求和运力，请先运行配送规划，再选择最近规划场景'
      "
    />
    <ComparisonPanel v-else-if="mode === 'compare'" :rows="data.rows" />
    <template v-else-if="f">
      <div class="grid">
        <div>
          <RoadTopologyPreview
            :nodes="nodes"
            :edges="edges"
            :replay="replay"
            :highlight-edge-key="f.v == null ? '' : undirectedEdgeKey(sites[f.u], sites[f.v])"
          />
          <small v-if="mode === 'dijkstra'">灰色未访问　蓝色候选　橙色当前　绿色已确定　红色最短路径</small>
          <small v-else
            >{{ mode === 'sa' && step !== limit ? '决策后路线' : '历史最优路线' }}　{{
              paths.map(order).join(' / ')
            }}</small
          >
        </div>
        <section>
          <strong>{{
            mode === 'ga'
              ? '第 ' + (step + 1) + ' 代'
              : mode === 'sa'
                ? '第 ' + (step + 1) + ' 次迭代'
                : '当前节点 ' + sites[f.u]
          }}</strong>
          <p class="log">{{ log }}</p>
          <template v-if="mode === 'dijkstra'">
            <table>
              <thead>
                <tr>
                  <th>站点</th>
                  <th>dist</th>
                  <th>parent</th>
                  <th>状态</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(id, i) in sites" :key="id" :class="{ active: i === f.v }">
                  <td>{{ id }}</td>
                  <td>{{ fmt(f.dist[i]) }}</td>
                  <td>{{ sites[f.parent[i]] ?? '—' }}</td>
                  <td>{{ f.visited[i] ? '已确定' : '未访问' }}</td>
                </tr>
              </tbody>
            </table>
            <p>
              最小优先队列　{{ f.queue.map(([d, i]) => sites[i] + ' (' + fmt(d) + ')').join('、') || '空' }}
            </p>
            <p v-if="f.path">
              回溯　{{ order(f.path) }} {{ step === limit ? ' · ' + fmt(data.distance) + ' km' : '' }}
            </p>
          </template>
          <GenerationDetail v-else-if="mode === 'ga'" :frame="f" :genes="data.genes" />
          <template v-else>
            <el-tag :type="f.accepted ? (f.delta > 0 ? 'warning' : 'success') : 'danger'">{{
              decision
            }}</el-tag>　温度 {{ fmt(f.temperature) }}　交换 {{ f.swap.map((i) => f.current[i]).join('、') }}
            <p>历史最优　{{ order(f.best) }}</p>
            <p>当前　{{ order(f.current) }}</p>
            <p>候选　{{ order(f.candidate) }}</p>
            <p>ΔE = {{ fmt(f.candidateCost) }} − {{ fmt(f.cost) }} = {{ fmt(f.delta) }}</p>
            <strong>{{
              f.delta < 0 ? '直接接受，无需抽样' : 'P = exp(−ΔE / T) = ' + f.probability.toPrecision(5)
            }}</strong>
            <p v-if="f.draw != null">随机数 r = {{ fmt(f.draw) }} {{ f.accepted ? '＜' : '≥' }} P</p>
          </template>
        </section>
      </div>
      <div class="row">
        <b>{{ step + 1 }} / {{ limit + 1 }}</b
        ><el-slider
          :model-value="step"
          :format-tooltip="(i) => i + 1"
          :max="limit"
          style="flex: 1; margin: 0 14px"
          @input="seek"
        />
      </div>
      <code :key="step">{{ operation }}</code>
      <div v-if="mode !== 'dijkstra'" class="grid">
        <HistoryPlot :series="costSeries" :step="step" :unit="mode === 'ga' ? '代' : '次'" />
        <HistoryPlot v-if="mode === 'sa'" :series="heat" :step="step" unit="次" />
        <p v-else>历史最优配送顺序　{{ order(f.best) }}</p>
      </div>
    </template>
  </el-card>
</template>
<style scoped>
code {
  display: block;
  background: #eef7f4;
  color: #146450;
  padding: 6px 12px;
  margin-bottom: 8px;
  animation: fade 0.23s ease-in;
}
@keyframes fade {
  from {
    opacity: 0.55;
  }
  to {
    opacity: 1;
  }
}

.analysis {
  font-size: 14px;
  color: var(--el-text-color-primary);
}
.analysis :deep(.row) {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}
.grid {
  display: grid;
  grid-template-columns: minmax(0, 1.28fr) minmax(0, 1fr);
  gap: 22px;
}
section p:not(.log) {
  margin: 10px 0;
}
section {
  max-height: 370px;
  overflow: auto;
  line-height: 1.45;
}
.log,
.active {
  background: #edf5ff;
  color: #105dab;
}
.log {
  padding: 9px 12px;
  margin: 8px 0;
  border-left: 3px solid #3089dc;
}
.analysis :deep(table) {
  border-collapse: collapse;
  width: 100%;
  text-align: left;
  font-variant-numeric: tabular-nums;
}
.analysis :deep(:is(th, td)) {
  padding: 6px 8px;
  border-bottom: 1px solid #e4eaf1;
}
.analysis :deep(th) {
  background: #f5f8fb;
}
.analysis :deep(small) {
  display: block;
  color: #50647c;
  font-size: 13px;
  margin: 6px 0;
  line-height: 1.5;
}
.analysis :deep(.topo-preview) {
  height: clamp(300px, 37vh, 340px);
  pointer-events: none;
}
.analysis :deep(.topo-preview__label) {
  font-size: 14px;
}
.analysis :deep(.topo-preview__dist) {
  font-size: 12px;
}
@media (max-width: 960px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
