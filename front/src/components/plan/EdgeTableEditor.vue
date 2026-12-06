<!--
  模块职责：纯双向无向道路网络编辑器（支持通车/封路状态切换、距离微调、增删道路与重新生成稀疏路网）。
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { Delete, Plus, Refresh } from '@element-plus/icons-vue'
import { computeEuclideanDistance } from '../../domain/plan/edge-factory.js'
import { formatDuration } from '../../utils/formatters.js'

const props = defineProps({
  /** 路段列表 [{ fromNo, toNo, distance, baseTimeMin, status, roadLevel }] */
  edges: { type: Array, default: () => [] },
  /** 站点列表，用于新增道路选择 */
  nodes: { type: Array, default: () => [] },
  /** 实时无向图连通性诊断 { connected, openEdgeCount, closedEdgeCount, unreachableSites } */
  connectivity: { type: Object, default: null },
})

const emit = defineEmits(['update-edge', 'add-edge', 'remove-edge', 'regenerate'])

const newFromNo = ref('')
const newToNo = ref('')
const newDistance = ref(null)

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

function patchEdge(index, patch) {
  emit('update-edge', { index, patch })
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
        <span>共 {{ edges.length }} 条无向道路</span>
        <el-tag v-if="connectivity" size="small" :type="connectivity.connected ? 'success' : 'danger'" effect="light">
          {{ connectivity.connected ? 'BFS 全图连通' : `不可达 ${connectivity.unreachableSites?.length ?? 0} 站` }}
        </el-tag>
        <el-tag v-if="connectivity && connectivity.closedEdgeCount > 0" size="small" type="warning" effect="plain">
          封路 {{ connectivity.closedEdgeCount }} 条
        </el-tag>
      </div>
      <el-button link type="primary" :icon="Refresh" @click="emit('regenerate')">
        重新生成稀疏路网
      </el-button>
    </div>

    <div v-if="nodes.length >= 2" class="edge-editor__add-bar">
      <el-select v-model="newFromNo" size="small" placeholder="端点 A" style="width: 112px" filterable>
        <el-option v-for="n in nodes" :key="n.siteNo" :label="`${n.siteName}(${n.siteNo})`" :value="n.siteNo" />
      </el-select>
      <span class="edge-editor__sep">↔</span>
      <el-select v-model="newToNo" size="small" placeholder="端点 B" style="width: 112px" filterable>
        <el-option v-for="n in nodes" :key="n.siteNo" :label="`${n.siteName}(${n.siteNo})`" :value="n.siteNo" />
      </el-select>
      <el-input-number
        v-model="newDistance"
        :min="0.1"
        :step="0.5"
        :precision="2"
        size="small"
        controls-position="right"
        style="width: 96px"
      />
      <el-button size="small" type="primary" plain :icon="Plus" @click="handleAdd">添加道路</el-button>
    </div>

    <el-table :data="edges" size="small" max-height="270" style="width: 100%">
      <el-table-column label="无向端点" min-width="115">
        <template #default="{ row }">
          <span class="mono">{{ row.fromNo }} ↔ {{ row.toNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="距离(km)" min-width="110">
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
      <el-table-column label="通车状态" width="96" align="center">
        <template #default="{ row, $index }">
          <el-switch
            :model-value="row.status !== 0"
            size="small"
            inline-prompt
            active-text="通"
            inactive-text="封"
            @update:model-value="patchEdge($index, { status: $event ? 1 : 0 })"
          />
        </template>
      </el-table-column>
      <el-table-column label="基准耗时" width="84">
        <template #default="{ row }">
          {{ row.status === 0 ? '封路' : row.baseTimeMin ? formatDuration(row.baseTimeMin) : '-' }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="58" align="center">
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

    <p class="edge-editor__hint">
      所有道路均为纯双向无向道路（邻接矩阵对称存储）；关闭「通车状态」即可模拟封路，路径搜索与 GA 规划会自动绕行或报告不可达。
    </p>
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
  margin-bottom: 8px;
}
.edge-editor__tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.edge-editor__add-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}
.edge-editor__sep {
  color: var(--app-text-tertiary);
  font-size: 12px;
}
.edge-editor__hint {
  margin: 10px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--app-text-tertiary);
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
</style>
