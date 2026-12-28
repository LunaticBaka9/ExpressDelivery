<!--
  模块职责：配送路网轻量级无向图拓扑连线预览——直观展示通车（实线）与封路断开（红虚线 + × 标记）状态，
  支持点击连线快速切换通车/封路，并标记因封路导致的不可达站点。
-->
<script setup>
import { computed } from 'vue'
import { buildRouteMapModel } from '../../domain/plan/route-geometry.js'
import { undirectedEdgeKey } from '../../domain/plan/edge-factory.js'

const props = defineProps({
  replay: Object,
  /** 站点列表 */
  nodes: { type: Array, default: () => [] },
  /** 无向道路列表 */
  edges: { type: Array, default: () => [] },
  /** 连通性诊断 { connected, openEdgeCount, closedEdgeCount, unreachableSites } */
  connectivity: { type: Object, default: null },
  /** 当前高亮的无向边键（如表格悬停联动） */
  highlightEdgeKey: { type: String, default: '' },
})

const emit = defineEmits(['toggle-edge', 'hover-edge'])

const unreachableSet = computed(() => new Set(props.connectivity?.unreachableSites ?? []))

/** 边索引映射，用于点击连线时定位回 edges 数组索引 */
const edgeIndexMap = computed(() => {
  const map = new Map()
  props.edges.forEach((edge, index) => {
    map.set(undirectedEdgeKey(edge.fromNo, edge.toNo), index)
  })
  return map
})

const topology = computed(() =>
  buildRouteMapModel({
    nodes: props.nodes,
    edges: props.edges,
    width: 640,
    height: 360,
    padding: 48,
  }),
)

const roadItems = computed(() =>
  topology.value.roadLines.map((road) => {
    const key = undirectedEdgeKey(road.fromNo, road.toNo)
    return {
      ...road,
      key,
      index: edgeIndexMap.value.get(key) ?? -1,
      isClosed: road.status === 0,
      isHighlighted: Boolean(props.highlightEdgeKey) && props.highlightEdgeKey === key,
    }
  }),
)

const hasClosed = computed(() => roadItems.value.some((road) => road.isClosed))
const hasUnreachable = computed(() => unreachableSet.value.size > 0)

function handleRoadClick(road) {
  if (!props.replay && road.index >= 0) {
    emit('toggle-edge', road.index)
  }
}
</script>

<template>
  <div class="topo-preview">
    <template v-if="topology.sites.length">
      <div class="topo-preview__canvas">
        <svg
          :viewBox="`0 0 ${topology.width} ${topology.height}`"
          preserveAspectRatio="xMidYMid meet"
          class="topo-preview__svg"
          role="img"
          aria-label="无向图路网拓扑预览"
        >

        <!-- 无向道路连线层 -->
        <g>
          <g
            v-for="road in roadItems"
            :key="road.key"
            class="topo-preview__edge"
            :class="{
              'topo-preview__edge--closed': road.isClosed,
              'topo-preview__edge--active': road.isHighlighted,
            }"
            @click="handleRoadClick(road)"
            @mouseenter="emit('hover-edge', road.key)"
            @mouseleave="emit('hover-edge', '')"
          >
            <title>
              {{ road.fromNo }} ↔ {{ road.toNo }}（{{ road.distance.toFixed(2) }} km ·
              {{ road.isClosed ? '封路断开' : '双向通车' }}）{{ replay ? '' : '点击切换状态' }}
            </title>

            <!-- 宽热区，便于点击和悬停 -->
            <line
              :x1="road.x1"
              :y1="road.y1"
              :x2="road.x2"
              :y2="road.y2"
              stroke="transparent"
              stroke-width="14"
            />

            <!-- 实际道路线段 -->
            <line
              :x1="road.x1"
              :y1="road.y1"
              :x2="road.x2"
              :y2="road.y2"
              :stroke="
                road.isClosed
                  ? '#ef4444'
                  : road.isHighlighted
                    ? '#2563eb'
                    : '#64748b'
              "
              :stroke-width="road.isHighlighted ? 2.8 : road.isClosed ? 2 : 1.7"
              :stroke-dasharray="road.isClosed ? '6 4' : undefined"
              :opacity="road.isClosed ? 0.85 : road.isHighlighted ? 1 : 0.72"
            />

            <line v-if="replay?.roads.has(road.key)" :x1="road.x1" :y1="road.y1"
              :x2="road.x2" :y2="road.y2" stroke="#dc2626" stroke-width="4" />
            <!-- 封路断开标记（中点红叉） -->
            <g v-if="road.isClosed" :transform="`translate(${road.mx}, ${road.my})`">
              <circle r="7.5" fill="#fef2f2" stroke="#ef4444" stroke-width="1.4" />
              <path d="M -3 -3 L 3 3 M 3 -3 L -3 3" stroke="#dc2626" stroke-width="1.6" stroke-linecap="round" />
            </g>

            <!-- 通车距离标签 -->
            <g v-else :transform="`translate(${road.mx}, ${road.my})`">
              <rect
                x="-16"
                y="-7.5"
                width="32"
                height="15"
                :fill="road.isHighlighted ? '#eff6ff' : '#ffffff'"
                :stroke="road.isHighlighted ? '#2563eb' : '#e2e8f0'"
                stroke-width="0.8"
                opacity="0.94"
              />
              <text
                y="3"
                text-anchor="middle"
                class="topo-preview__dist"
                :class="{ 'topo-preview__dist--active': road.isHighlighted }"
              >
                {{ road.distance.toFixed(1) }}
              </text>
            </g>
          </g>
        </g>

        <!-- 站点节点层 -->
        <g v-for="site in topology.sites" :key="site.siteNo" class="topo-preview__node">
          <title>{{ site.siteName }} ({{ site.siteNo }})</title>

          <!-- 不可达预警虚线环 -->
          <circle
            v-if="unreachableSet.has(site.siteNo)"
            :cx="site.x"
            :cy="site.y"
            r="11.5"
            fill="rgba(239, 68, 68, 0.08)"
            stroke="#ef4444"
            stroke-width="1.4"
            stroke-dasharray="3 2"
          />

          <circle
            v-if="replay" :cx="site.x" :cy="site.y" r="9"
            :fill="replay.colors.get(site.siteNo) || '#94a3b8'" stroke="white" stroke-width="2"
          />
          <circle
            v-else-if="site.isCenter"
            :cx="site.x"
            :cy="site.y"
            r="7.5"
            fill="#1f2937"
            stroke="#ffffff"
            stroke-width="2.4"
          />
          <circle
            v-else
            :cx="site.x"
            :cy="site.y"
            r="5.5"
            :fill="unreachableSet.has(site.siteNo) ? '#fef2f2' : '#ffffff'"
            :stroke="unreachableSet.has(site.siteNo) ? '#dc2626' : '#2563eb'"
            stroke-width="2.2"
          />

          <text
            :x="site.x + 9"
            :y="site.y - 6"
            class="topo-preview__label"
            :class="{
              'topo-preview__label--center': site.isCenter,
              'topo-preview__label--unreachable': unreachableSet.has(site.siteNo),
            }"
          >
            {{ site.siteNo }} {{ replay ? '' : site.siteName }}
          </text>
        </g>
        </svg>
      </div>

      <div v-if="!replay" class="topo-preview__bar">
        <div class="topo-preview__legend">
          <span class="topo-preview__legend-item">
            <i class="legend-line legend-line--open" />通车
          </span>
          <span class="topo-preview__legend-item">
            <i class="legend-line legend-line--closed" />封路断开
          </span>
          <span class="topo-preview__legend-item">
            <i class="legend-dot legend-dot--center" />中心
          </span>
          <span v-if="hasUnreachable" class="topo-preview__legend-item topo-preview__legend-item--danger">
            <i class="legend-dot legend-dot--unreachable" />不可达站点
          </span>
        </div>
        <span class="topo-preview__tip">
          {{ hasClosed ? '红叉虚线已断开 · ' : '' }}点击连线可快速切换通车/封路
        </span>
      </div>
    </template>

    <div v-else class="topo-preview__empty">暂无可绘制的站点拓扑</div>
  </div>
</template>

<style scoped>
.topo-preview {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 300px;
  border: 1px solid var(--app-border);
  background: #fbfcfe;
}
.topo-preview__canvas {
  flex: 1 1 auto;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 260px;
  background-color: #fbfcfe;
  background-image:
    linear-gradient(to right, #eef1f6 1px, transparent 1px),
    linear-gradient(to bottom, #eef1f6 1px, transparent 1px);
  background-size: 32px 32px;
}
.topo-preview__svg {
  display: block;
  width: 100%;
  height: 100%;
}
.topo-preview__edge {
  cursor: pointer;
}
.topo-preview__dist {
  font-size: 8.5px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  fill: #64748b;
  pointer-events: none;
}
.topo-preview__dist--active {
  fill: #1d4ed8;
  font-weight: 600;
}
.topo-preview__label {
  font-size: 9.5px;
  fill: #334155;
  pointer-events: none;
}
.topo-preview__label--center {
  font-weight: 600;
  fill: #111827;
}
.topo-preview__label--unreachable {
  fill: #dc2626;
  font-weight: 600;
}
.topo-preview__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 6px 10px;
  border-top: 1px solid var(--app-border);
  background: #f8fafc;
  font-size: 11.5px;
  color: var(--app-text-secondary);
}
.topo-preview__legend {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
.topo-preview__legend-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.topo-preview__legend-item--danger {
  color: #dc2626;
}
.legend-line {
  display: inline-block;
  width: 14px;
  height: 2px;
}
.legend-line--open {
  background: #64748b;
}
.legend-line--closed {
  background: repeating-linear-gradient(90deg, #ef4444 0 4px, transparent 4px 7px);
}
.legend-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 100%;
}
.legend-dot--center {
  background: #1f2937;
}
.legend-dot--unreachable {
  background: #fef2f2;
  border: 1.5px dashed #dc2626;
}
.topo-preview__tip {
  color: var(--app-text-tertiary);
}
.topo-preview__empty {
  padding: 18px;
  text-align: center;
  font-size: 12.5px;
  color: var(--app-text-tertiary);
}
</style>
