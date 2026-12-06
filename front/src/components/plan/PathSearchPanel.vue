<!--
  模块职责：最短路径搜索面板——基于纯双向无向图邻接矩阵执行 Dijkstra / A* 搜索，展示中转节点、分段明细与拓扑图。
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'
import RouteMap from './RouteMap.vue'
import { buildRouteMapModel } from '../../domain/plan/route-geometry.js'
import { formatDistance, formatDuration } from '../../utils/formatters.js'

const props = defineProps({
  /** 当前场景站点 */
  nodes: { type: Array, default: () => [] },
  /** 当前无向路网边 */
  edges: { type: Array, default: () => [] },
  /** 搜索中 */
  loading: { type: Boolean, default: false },
  /** 归一化后的搜索结果 */
  result: { type: Object, default: null },
  /** 请求错误（ApiError） */
  error: { type: Object, default: null },
})

const emit = defineEmits(['search'])

const SEARCH_ALGORITHMS = [
  { label: 'Dijkstra', value: 'dijkstra' },
  { label: 'A*', value: 'astar' },
]

const startNo = ref('')
const endNo = ref('')
const algorithm = ref('dijkstra')

const centerNode = computed(() => props.nodes.find((node) => node.siteType === 'CENTER'))
const nodeMap = computed(() => new Map(props.nodes.map((node) => [node.siteNo, node])))

watch(
  () => props.nodes,
  (nodes) => {
    if (!nodes.length) return
    if (!startNo.value || !nodes.some((node) => node.siteNo === startNo.value)) {
      startNo.value = centerNode.value?.siteNo ?? nodes[0].siteNo
    }
    if (!endNo.value || !nodes.some((node) => node.siteNo === endNo.value)) {
      endNo.value = nodes[nodes.length - 1]?.siteNo ?? nodes[0].siteNo
    }
  },
  { immediate: true },
)

const pathItems = computed(() =>
  (props.result?.path ?? []).map((siteNo, index, list) => ({
    siteNo,
    siteName: nodeMap.value.get(siteNo)?.siteName ?? siteNo,
    role: index === 0 ? '起点' : index === list.length - 1 ? '终点' : '中转',
    tagType: index === 0 ? 'success' : index === list.length - 1 ? 'danger' : 'warning',
  })),
)

const searchMapModel = computed(() =>
  buildRouteMapModel({
    nodes: props.nodes,
    edges: props.edges,
    highlightPath: props.result?.reachable ? props.result.path : [],
    width: 760,
    height: 340,
  }),
)

function handleSearch() {
  emit('search', {
    startNo: startNo.value,
    endNo: endNo.value,
    algorithm: algorithm.value,
  })
}
</script>

<template>
  <div class="page-stack">
    <el-card shadow="never" class="panel-card">
      <template #header>
        <div class="card-header">
          <span>最短路径搜索（任务 1 · 纯双向无向邻接矩阵）</span>
          <span class="card-header__hint">严格沿着通车无向道路搜索最短路径及中转节点</span>
        </div>
      </template>

      <el-form inline class="search-form">
        <el-form-item label="起点">
          <el-select v-model="startNo" placeholder="选择起点" style="width: 170px" filterable>
            <el-option
              v-for="node in nodes"
              :key="node.siteNo"
              :label="`${node.siteName} (${node.siteNo})`"
              :value="node.siteNo"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="终点">
          <el-select v-model="endNo" placeholder="选择终点" style="width: 170px" filterable>
            <el-option
              v-for="node in nodes"
              :key="node.siteNo"
              :label="`${node.siteName} (${node.siteNo})`"
              :value="node.siteNo"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="算法">
          <el-radio-group v-model="algorithm">
            <el-radio-button
              v-for="item in SEARCH_ALGORITHMS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" :loading="loading" @click="handleSearch">
            搜索路径
          </el-button>
        </el-form-item>
      </el-form>

      <el-alert
        v-if="error"
        type="error"
        show-icon
        :closable="false"
        :title="error.message"
        description="请确认后端与算法服务已启动。"
      />

      <div v-if="result" class="search-result">
        <el-alert
          v-if="!result.reachable"
          type="warning"
          show-icon
          :closable="false"
          title="起点与终点在当前通车无向路网中不可达"
          description="可能存在封路或未连线站点，请在「场景与参数」页查看通车状态或补充无向道路。"
        />
        <template v-else>
          <div class="search-result__metrics">
            <span>路径长度 <strong>{{ formatDistance(result.totalDistance) }}</strong></span>
            <span>预计通行 <strong>{{ formatDuration(result.totalTimeMin) }}</strong></span>
            <span>途经节点 <strong>{{ result.path.length }}</strong></span>
            <span>中转站点 <strong>{{ result.transitNodes.length }}</strong></span>
            <span>路段跳数 <strong>{{ result.hopCount }}</strong></span>
            <el-tag size="small" effect="plain">算法：{{ result.algorithm }}</el-tag>
            <el-tag v-if="result.graphSummary" size="small" :type="result.graphSummary.connected ? 'success' : 'warning'" effect="plain">
              无向图通车 {{ result.graphSummary.openEdgeCount }} 条 / 封路 {{ result.graphSummary.closedEdgeCount }} 条
            </el-tag>
          </div>
          <div class="path-chain">
            <template v-for="(item, index) in pathItems" :key="`${item.siteNo}-${index}`">
              <el-tag :type="item.tagType" effect="light">
                [{{ item.role }}] {{ item.siteName }} ({{ item.siteNo }})
              </el-tag>
              <span v-if="index < pathItems.length - 1" class="path-chain__arrow">→</span>
            </template>
          </div>

          <el-table
            v-if="result.edgeSegments?.length"
            :data="result.edgeSegments"
            size="small"
            class="segment-table"
          >
            <el-table-column label="路段（双向无向）" min-width="180">
              <template #default="{ row }">
                {{ nodeMap.get(row.fromNo)?.siteName || row.fromNo }} ({{ row.fromNo }})
                →
                {{ nodeMap.get(row.toNo)?.siteName || row.toNo }} ({{ row.toNo }})
              </template>
            </el-table-column>
            <el-table-column label="距离" width="110">
              <template #default="{ row }">{{ formatDistance(row.distance) }}</template>
            </el-table-column>
            <el-table-column label="耗时" width="110">
              <template #default="{ row }">{{ formatDuration(row.timeMin) }}</template>
            </el-table-column>
            <el-table-column prop="roadLevel" label="道路等级" width="110" />
          </el-table>
        </template>
      </div>

      <el-empty
        v-else
        description="选择起点、终点与算法后点击「搜索路径」"
        :image-size="80"
      />
    </el-card>

    <el-card shadow="never" class="panel-card">
      <template #header>
        <div class="card-header">
          <span>无向路网与最短路径预览</span>
          <span class="card-header__hint">绿色起点 / 橙色中转 / 红色终点，虚线为封路</span>
        </div>
      </template>
      <RouteMap :map="searchMapModel" />
    </el-card>
  </div>
</template>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}
.card-header__hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--app-text-tertiary);
}
.search-form {
  margin-top: 4px;
}
.search-result {
  margin-top: 6px;
  padding: 14px 16px;
  border-radius: 0px;
  background: #fbfcfe;
  border: 1px solid var(--app-border);
}
.search-result__metrics {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--app-text-tertiary);
  margin-bottom: 12px;
}
.search-result__metrics strong {
  color: var(--app-text-primary);
}
.path-chain {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.path-chain__arrow {
  color: var(--app-text-tertiary);
}
.segment-table {
  margin-top: 12px;
}
</style>
