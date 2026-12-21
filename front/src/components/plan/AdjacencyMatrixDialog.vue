<!--
  模块职责：无向图邻接矩阵预览弹窗——对称展示当前场景路网的通车距离/基准耗时、封路断开与无直连状态。
-->
<script setup>
import { computed, ref } from 'vue'
import { undirectedEdgeKey } from '../../domain/plan/edge-factory.js'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  nodes: { type: Array, default: () => [] },
  edges: { type: Array, default: () => [] },
  connectivity: { type: Object, default: null },
})

const emit = defineEmits(['update:modelValue'])

const metric = ref('distance')

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val),
})

const edgeLookup = computed(() => {
  const map = new Map()
  for (const edge of props.edges) {
    map.set(undirectedEdgeKey(edge.fromNo, edge.toNo), edge)
  }
  return map
})

const matrixRows = computed(() =>
  props.nodes.map((rowNode) => ({
    node: rowNode,
    cells: props.nodes.map((colNode) => {
      if (rowNode.siteNo === colNode.siteNo) {
        return { kind: 'self', text: '0', title: `${rowNode.siteName}（自身）` }
      }
      const edge = edgeLookup.value.get(undirectedEdgeKey(rowNode.siteNo, colNode.siteNo))
      if (!edge) {
        return {
          kind: 'none',
          text: '∞',
          title: `${rowNode.siteNo} ↔ ${colNode.siteNo}：无直接道路`,
        }
      }
      if (edge.status === 0) {
        return {
          kind: 'closed',
          text: '封路',
          title: `${rowNode.siteNo} ↔ ${colNode.siteNo}：已封路（原距 ${Number(edge.distance || 0).toFixed(2)} km，计算按 ∞ 处理）`,
        }
      }
      const val =
        metric.value === 'time'
          ? `${Number(edge.baseTimeMin || 0).toFixed(1)}`
          : `${Number(edge.distance || 0).toFixed(2)}`
      return {
        kind: 'open',
        text: val,
        title: `${rowNode.siteNo} ↔ ${colNode.siteNo}：双向通车 · ${Number(edge.distance || 0).toFixed(2)} km / ${Number(edge.baseTimeMin || 0).toFixed(1)} min`,
      }
    }),
  })),
)

const openCount = computed(() => props.edges.filter((e) => e.status !== 0).length)
const closedCount = computed(() => props.edges.filter((e) => e.status === 0).length)
</script>

<template>
  <el-dialog
    v-model="visible"
    title="无向图邻接矩阵预览"
    width="860px"
    destroy-on-close
    align-center
  >
    <div class="matrix-toolbar">
      <div class="matrix-toolbar__meta">
        <el-tag size="small" type="info" effect="plain">顶点 {{ nodes.length }}</el-tag>
        <el-tag size="small" type="success" effect="light">通车边 {{ openCount }}</el-tag>
        <el-tag v-if="closedCount > 0" size="small" type="danger" effect="light">
          封路 {{ closedCount }}
        </el-tag>
        <el-tag
          v-if="connectivity"
          size="small"
          :type="connectivity.connected ? 'success' : 'danger'"
          effect="plain"
        >
          {{ connectivity.connected ? '全图连通' : `不可达 ${connectivity.unreachableSites?.length ?? 0} 站` }}
        </el-tag>
        <span class="matrix-toolbar__note">对称无向矩阵：M[i][j] = M[j][i]</span>
      </div>

      <el-radio-group v-model="metric" size="small">
        <el-radio-button value="distance">距离 (km)</el-radio-button>
        <el-radio-button value="time">基准耗时 (min)</el-radio-button>
      </el-radio-group>
    </div>

    <div v-if="nodes.length" class="matrix-scroll">
      <table class="adj-matrix">
        <thead>
          <tr>
            <th class="adj-matrix__corner">站点</th>
            <th
              v-for="col in nodes"
              :key="col.siteNo"
              class="adj-matrix__col-head"
              :class="{ 'is-center': col.siteType === 'CENTER' }"
              :title="`${col.siteName} (${col.siteNo})`"
            >
              <div class="adj-matrix__code">{{ col.siteNo }}</div>
              <div class="adj-matrix__name">{{ col.siteName }}</div>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in matrixRows" :key="row.node.siteNo">
            <th
              class="adj-matrix__row-head"
              :class="{ 'is-center': row.node.siteType === 'CENTER' }"
              :title="`${row.node.siteName} (${row.node.siteNo})`"
            >
              <span class="adj-matrix__code">{{ row.node.siteNo }}</span>
              <span class="adj-matrix__name">{{ row.node.siteName }}</span>
            </th>
            <td
              v-for="(cell, colIndex) in row.cells"
              :key="colIndex"
              :title="cell.title"
              :class="['adj-matrix__cell', `adj-matrix__cell--${cell.kind}`]"
            >
              {{ cell.text }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <el-empty v-else description="暂无站点数据" :image-size="72" />

    <div class="matrix-legend">
      <span><i class="swatch swatch--open" />通车权值（{{ metric === 'time' ? 'min' : 'km' }}）</span>
      <span><i class="swatch swatch--closed" />封路（计算视为 ∞）</span>
      <span><i class="swatch swatch--none" />无直连（∞）</span>
      <span><i class="swatch swatch--self" />对角线（0）</span>
    </div>
  </el-dialog>
</template>

<style scoped>
.matrix-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}
.matrix-toolbar__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.matrix-toolbar__note {
  font-size: 12px;
  color: var(--app-text-tertiary);
}
.matrix-scroll {
  max-height: 460px;
  overflow: auto;
  border: 1px solid var(--app-border);
}
.adj-matrix {
  width: 100%;
  border-collapse: separate;
  border-spacing: 0;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.adj-matrix th,
.adj-matrix td {
  border-right: 1px solid #eef1f6;
  border-bottom: 1px solid #eef1f6;
  padding: 6px 8px;
  text-align: center;
  white-space: nowrap;
}
.adj-matrix__corner {
  position: sticky;
  top: 0;
  left: 0;
  z-index: 3;
  background: #f1f5f9;
  color: var(--app-text-secondary);
  font-weight: 600;
  min-width: 112px;
  text-align: left !important;
}
.adj-matrix__col-head {
  position: sticky;
  top: 0;
  z-index: 2;
  background: #f8fafc;
  min-width: 68px;
  font-weight: 600;
}
.adj-matrix__row-head {
  position: sticky;
  left: 0;
  z-index: 1;
  background: #f8fafc;
  text-align: left !important;
  font-weight: 600;
}
.adj-matrix__row-head .adj-matrix__name {
  margin-left: 6px;
}
.adj-matrix__col-head.is-center,
.adj-matrix__row-head.is-center {
  background: #eff6ff;
  color: #1d4ed8;
}
.adj-matrix__code {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.adj-matrix__name {
  font-size: 10.5px;
  font-weight: 400;
  color: var(--app-text-tertiary);
  max-width: 64px;
  overflow: hidden;
  text-overflow: ellipsis;
}
.adj-matrix__cell {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  transition: background-color 0.12s ease;
}
.adj-matrix__cell--self {
  background: #f8fafc;
  color: #94a3b8;
}
.adj-matrix__cell--none {
  background: #ffffff;
  color: #cbd5e1;
}
.adj-matrix__cell--open {
  background: #eff6ff;
  color: #1d4ed8;
  font-weight: 600;
}
.adj-matrix__cell--closed {
  background: #fef2f2;
  color: #dc2626;
  font-weight: 500;
}
.matrix-legend {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--app-text-secondary);
}
.matrix-legend span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.swatch {
  display: inline-block;
  width: 12px;
  height: 12px;
  border: 1px solid #d0d7e2;
}
.swatch--open {
  background: #eff6ff;
  border-color: #93c5fd;
}
.swatch--closed {
  background: #fef2f2;
  border-color: #fca5a5;
}
.swatch--none {
  background: #ffffff;
}
.swatch--self {
  background: #f1f5f9;
}
</style>
