<!--
  模块职责：纯双向无向道路网络编辑器（含轻量拓扑连线预览、邻接矩阵弹窗、通车/封路切换、距离微调、增删道路与重新生成稀疏路网）。
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { Delete, Grid, Plus, Refresh, View } from '@element-plus/icons-vue'
import { computeEuclideanDistance, undirectedEdgeKey } from '../../domain/plan/edge-factory.js'
import { formatDuration } from '../../utils/formatters.js'
import RoadTopologyPreview from './RoadTopologyPreview.vue'
import AdjacencyMatrixDialog from './AdjacencyMatrixDialog.vue'

const props = defineProps({
  /** 路段列表 [{ fromNo, toNo, distance, baseTimeMin, status, roadLevel }] */
  edges: { type: Array, default: () => [] },
  /** 站点列表，用于新增道路选择、拓扑与矩阵预览 */
  nodes: { type: Array, default: () => [] },
  /** 实时无向图连通性诊断 { connected, openEdgeCount, closedEdgeCount, unreachableSites } */
  connectivity: { type: Object, default: null },
})

const emit = defineEmits(['update-edge', 'add-edge', 'remove-edge', 'regenerate'])

const newFromNo = ref('')
const newToNo = ref('')
const newDistance = ref(null)
const showTopology = ref(true)
const matrixVisible = ref(false)
const hoveredEdgeKey = ref('')

const nodeMap = computed(() => new Map(props.nodes.map((n) => [n.siteNo, n])))

watch(
  () => props.nodes,
  (list) => {
    if (!list.length) {
      newFromNo.value = ''
      newToNo.value = ''
      return
    }
    if (!newFromNo.value || !list.some((n) => n.siteNo === newFromNo.value)) {
      newFromNo.value = list[0]?.siteNo ?? ''
    }
    if (!newToNo.value || !list.some((n) => n.siteNo === newToNo.value) || newToNo.value === newFromNo.value) {
      newToNo.value = list.find((n) => n.siteNo !== newFromNo.value)?.siteNo ?? ''
    }
  },
  { immediate: true },
)

watch([newFromNo, newToNo], ([a, b]) => {
  const ua = nodeMap.value.get(a)
  const vb = nodeMap.value.get(b)
  if (ua && vb && a !== b) {
    const d = computeEuclideanDistance(ua, vb)
    newDistance.value = d > 0 ? d : 1.0
  }
})

function siteDisplay(siteNo) {
  const node = nodeMap.value.get(siteNo)
  return node ? `${node.siteName} (${node.siteNo})` : siteNo
}

function siteShortName(siteNo) {
  return nodeMap.value.get(siteNo)?.siteName ?? ''
}

function patchEdge(index, patch) {
  emit('update-edge', { index, patch })
}

function handleToggleEdgeByIndex(index) {
  const target = props.edges[index]
  if (!target) return
  patchEdge(index, { status: target.status === 0 ? 1 : 0 })
}

function handleRowEnter(row) {
  hoveredEdgeKey.value = undirectedEdgeKey(row.fromNo, row.toNo)
}

function handleRowLeave() {
  hoveredEdgeKey.value = ''
}

function handleAdd() {
  emit('add-edge', {
    fromNo: newFromNo.value,
    toNo: newToNo.value,
    distance: newDistance.value,
    status: 1,
  })
}
</script>

<template>
  <div class="edge-editor">
    <div class="edge-editor__summary">
      <div class="edge-editor__tags">
        <span class="edge-editor__count">共 {{ edges.length }} 条道路</span>
        <el-tag v-if="connectivity" size="small" :type="connectivity.connected ? 'success' : 'danger'" effect="light">
          {{ connectivity.connected ? '全图连通' : `不可达 ${connectivity.unreachableSites?.length ?? 0} 站` }}
        </el-tag>
        <el-tag v-if="connectivity && connectivity.closedEdgeCount > 0" size="small" type="danger" effect="plain">
          封路 {{ connectivity.closedEdgeCount }} 条
        </el-tag>
      </div>

      <div class="edge-editor__tools">
        <el-button
          size="small"
          plain
          :type="showTopology ? 'primary' : 'default'"
          :icon="View"
          @click="showTopology = !showTopology"
        >
          {{ showTopology ? '隐藏拓扑' : '拓扑预览' }}
        </el-button>
        <el-button
          size="small"
          plain
          :icon="Grid"
          :disabled="!nodes.length"
          @click="matrixVisible = true"
        >
          邻接矩阵
        </el-button>
        <el-button size="small" link type="primary" :icon="Refresh" @click="emit('regenerate')">
          重生成稀疏路网
        </el-button>
      </div>
    </div>

    <div class="edge-editor__workspace" :class="{ 'edge-editor__workspace--split': showTopology && nodes.length }">
      <div v-if="showTopology && nodes.length" class="edge-editor__topology">
        <RoadTopologyPreview
          :nodes="nodes"
          :edges="edges"
          :connectivity="connectivity"
          :highlight-edge-key="hoveredEdgeKey"
          @toggle-edge="handleToggleEdgeByIndex"
          @hover-edge="hoveredEdgeKey = $event"
        />
      </div>

      <div class="edge-editor__table-pane">
        <div v-if="nodes.length >= 2" class="edge-editor__add-bar">
          <el-select
            v-model="newFromNo"
            size="small"
            placeholder="选择起点站点"
            class="edge-editor__site-select"
            filterable
          >
            <el-option
              v-for="n in nodes"
              :key="n.siteNo"
              :label="`${n.siteName} (${n.siteNo})`"
              :value="n.siteNo"
            />
          </el-select>
          <span class="edge-editor__sep">↔</span>
          <el-select
            v-model="newToNo"
            size="small"
            placeholder="选择终点站点"
            class="edge-editor__site-select"
            filterable
          >
            <el-option
              v-for="n in nodes"
              :key="n.siteNo"
              :label="`${n.siteName} (${n.siteNo})`"
              :value="n.siteNo"
            />
          </el-select>
          <el-input-number
            v-model="newDistance"
            :min="0.1"
            :step="0.5"
            :precision="2"
            size="small"
            controls-position="right"
            class="edge-editor__dist-input"
          />
          <el-button size="small" type="primary" plain :icon="Plus" @click="handleAdd">添加道路</el-button>
        </div>

        <el-table
          :data="edges"
          size="small"
          max-height="340"
          style="width: 100%"
          @cell-mouse-enter="handleRowEnter"
          @cell-mouse-leave="handleRowLeave"
        >
          <el-table-column label="连接站点" min-width="170">
            <template #default="{ row }">
              <div class="edge-pair" :class="{ 'edge-pair--closed': row.status === 0 }" :title="`${siteDisplay(row.fromNo)} ↔ ${siteDisplay(row.toNo)}`">
                <span class="mono">{{ row.fromNo }} ↔ {{ row.toNo }}</span>
                <span v-if="siteShortName(row.fromNo) || siteShortName(row.toNo)" class="edge-pair__names">
                  {{ siteShortName(row.fromNo) }} ↔ {{ siteShortName(row.toNo) }}
                </span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="距离(km)" width="118">
            <template #default="{ row, $index }">
              <el-input-number
                :model-value="row.distance"
                :min="0.01"
                :step="0.5"
                :precision="2"
                size="small"
                controls-position="right"
                style="width: 100%"
                @update:model-value="patchEdge($index, { distance: $event })"
              />
            </template>
          </el-table-column>
          <el-table-column label="通车状态" width="88" align="center">
            <template #default="{ row, $index }">
              <el-switch
                :model-value="row.status !== 0"
                size="small"
                inline-prompt
                active-text="通"
                inactive-text="封"
                style="--el-switch-on-color: #16a34a; --el-switch-off-color: #ef4444"
                @update:model-value="patchEdge($index, { status: $event ? 1 : 0 })"
              />
            </template>
          </el-table-column>
          <el-table-column label="基准耗时" width="86">
            <template #default="{ row }">
              <span v-if="row.status === 0" class="status-closed">已断开</span>
              <span v-else>{{ row.baseTimeMin ? formatDuration(row.baseTimeMin) : '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="52" align="center">
            <template #default="{ $index }">
              <el-button
                link
                type="danger"
                :icon="Delete"
                title="删除道路"
                @click="emit('remove-edge', $index)"
              />
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <AdjacencyMatrixDialog
      v-model="matrixVisible"
      :nodes="nodes"
      :edges="edges"
      :connectivity="connectivity"
    />
  </div>
</template>

<style scoped>
.edge-editor__summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
  color: var(--app-text-secondary);
  margin-bottom: 10px;
}
.edge-editor__tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.edge-editor__count {
  font-weight: 500;
  color: var(--app-text-primary);
}
.edge-editor__tools {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.edge-editor__workspace {
  display: block;
}
.edge-editor__workspace--split {
  display: grid;
  grid-template-columns: minmax(320px, 0.95fr) minmax(0, 1.15fr);
  gap: 16px;
  align-items: stretch;
}
.edge-editor__topology {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.edge-editor__table-pane {
  min-width: 0;
}
.edge-editor__add-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
  padding: 8px 10px;
  background: #f8fafc;
  border: 1px solid var(--app-border);
}
@media (max-width: 1100px) {
  .edge-editor__workspace--split {
    grid-template-columns: 1fr;
  }
}
.edge-editor__site-select {
  flex: 1 1 176px;
  min-width: 168px;
}
.edge-editor__dist-input {
  width: 106px;
  flex-shrink: 0;
}
.edge-editor__sep {
  color: var(--app-text-tertiary);
  font-size: 13px;
  flex-shrink: 0;
}
.edge-pair {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
}
.edge-pair--closed .mono {
  color: #dc2626;
  text-decoration: line-through;
}
.edge-pair__names {
  font-size: 11.5px;
  color: var(--app-text-tertiary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status-closed {
  color: #dc2626;
  font-size: 12px;
  font-weight: 500;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  flex-shrink: 0;
}
</style>
