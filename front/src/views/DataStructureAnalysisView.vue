<!--
  管理员数据结构分析页：仅做真实业务数据的只读可视化，不改变运单、道路或规划流程。
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { useServices } from '../composables/use-services.js'
import { createCenterSite, createMerchantSite } from '../domain/plan/site-factory.js'
import { buildGraphAnalysis } from '../features/datastructure/graph-analysis.js'
import { WAYBILL_STATUS_TAG_MAP } from '../features/waybill/waybill-meta.js'
import RoadTopologyPreview from '../components/plan/RoadTopologyPreview.vue'
import TrackingChainVisualizer from '../components/datastructure/TrackingChainVisualizer.vue'
import StatCard from '../components/common/StatCard.vue'
import { formatDateTime } from '../utils/formatters.js'

const services = useServices()
const activeTab = ref('graph')
const loading = ref(false)
const loadError = ref('')
const centers = ref([])
const merchants = ref([])
const roads = ref([])
const waybills = ref([])
const hashMetrics = ref({})
const roadHistory = ref({ pendingUndo: [], metrics: {} })
const selectedStart = ref('')

const selectedWaybillNo = ref('')
const trackingEvents = ref([])
const trackingLoading = ref(false)
const trackingError = ref('')
let trackingRequestId = 0

const graphNodes = computed(() => [
  ...centers.value.map(createCenterSite),
  ...merchants.value.map(createMerchantSite),
])
const graphEdges = computed(() => roads.value.map((road) => ({
  ...road,
  fromNo: road.fromSiteNo,
  toNo: road.toSiteNo,
})))
const graphAnalysis = computed(() => buildGraphAnalysis(
  graphNodes.value,
  graphEdges.value,
  selectedStart.value,
))
const graphConnectivity = computed(() => ({
  connected: graphAnalysis.value.connected,
  openEdgeCount: graphAnalysis.value.openEdgeCount,
  closedEdgeCount: graphAnalysis.value.closedEdgeCount,
  unreachableSites: graphAnalysis.value.unreachableSites,
}))
const selectedWaybill = computed(() => (
  waybills.value.find((item) => item.waybillNo === selectedWaybillNo.value) ?? null
))
const pendingUndo = computed(() => (
  Array.isArray(roadHistory.value?.pendingUndo) ? roadHistory.value.pendingUndo : []
))
const stackMetrics = computed(() => roadHistory.value?.metrics ?? {})

function siteName(siteNo) {
  const site = graphNodes.value.find((item) => item.siteNo === siteNo)
  return site ? `${site.siteName}（${siteNo}）` : siteNo
}

async function loadTracking() {
  const waybillNo = selectedWaybillNo.value
  const requestId = ++trackingRequestId
  if (!waybillNo) {
    trackingEvents.value = []
    trackingError.value = ''
    return
  }
  trackingLoading.value = true
  trackingError.value = ''
  try {
    const result = await services.waybills.getTracking(waybillNo, 'asc')
    if (requestId === trackingRequestId) {
      trackingEvents.value = Array.isArray(result) ? result : []
    }
  } catch (error) {
    if (requestId === trackingRequestId) {
      trackingEvents.value = []
      trackingError.value = error?.message || '物流事件加载失败'
    }
  } finally {
    if (requestId === trackingRequestId) trackingLoading.value = false
  }
}

async function loadAll() {
  loading.value = true
  loadError.value = ''
  try {
    const [centerData, merchantData, roadData, waybillData, hashData, historyData] = await Promise.all([
      services.centers.list(),
      services.merchants.list(),
      services.roads.list(),
      services.waybills.list(),
      services.waybills.getHashMetrics(),
      services.roads.history(),
    ])
    centers.value = Array.isArray(centerData) ? centerData : []
    merchants.value = Array.isArray(merchantData) ? merchantData : []
    roads.value = Array.isArray(roadData) ? roadData : []
    waybills.value = Array.isArray(waybillData) ? waybillData : []
    hashMetrics.value = hashData ?? {}
    roadHistory.value = historyData ?? { pendingUndo: [], metrics: {} }

    const availableStarts = graphNodes.value.map((node) => node.siteNo)
    if (!availableStarts.includes(selectedStart.value)) {
      selectedStart.value = graphNodes.value.find((node) => node.siteType === 'CENTER')?.siteNo
        ?? availableStarts[0]
        ?? ''
    }
    if (!waybills.value.some((item) => item.waybillNo === selectedWaybillNo.value)) {
      selectedWaybillNo.value = waybills.value[0]?.waybillNo ?? ''
    }
    await loadTracking()
  } catch (error) {
    loadError.value = error?.message || '数据结构运行数据加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <div class="page-stack analysis-page">
    <el-card shadow="never" class="panel-card">
      <div class="card-header">
        <div>
          <strong>真实业务对象可视化</strong>
          <p class="header-hint">只读分析，不修改道路、运单或配送规划数据</p>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新运行数据</el-button>
      </div>
    </el-card>

    <el-alert
      v-if="loadError"
      type="error"
      show-icon
      :closable="false"
      :title="loadError"
    >
      <el-button link type="primary" @click="loadAll">重新加载</el-button>
    </el-alert>

    <el-tabs v-model="activeTab" class="analysis-tabs">
      <el-tab-pane label="图结构" name="graph">
        <div class="tab-content" v-loading="loading">
          <el-alert
            type="info"
            :closable="false"
            title="图用站点和道路表达配送网络。稀疏路网适合邻接表，BFS/DFS 的遍历复杂度均为 O(V + E)，邻接表空间复杂度为 O(V + E)。"
          />
          <div class="stat-grid analysis-stats">
            <StatCard label="配送站点数量" :value="graphNodes.length" icon="Location" tone="blue" />
            <StatCard label="道路数量" :value="roads.length" :hint="`${graphAnalysis.openEdgeCount} 条通车 / ${graphAnalysis.closedEdgeCount} 条封闭`" icon="Guide" tone="green" />
            <StatCard label="孤立站点" :value="graphAnalysis.isolatedSites.length" hint="按当前通车道路计算" icon="Warning" tone="orange" />
          </div>

          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="card-header">
                <span>现有路网拓扑</span>
                <el-select v-model="selectedStart" placeholder="遍历起点" style="width: 240px">
                  <el-option
                    v-for="node in graphNodes"
                    :key="node.siteNo"
                    :label="siteName(node.siteNo)"
                    :value="node.siteNo"
                  />
                </el-select>
              </div>
            </template>
            <RoadTopologyPreview :nodes="graphNodes" :edges="graphEdges" :connectivity="graphConnectivity" />
          </el-card>

          <div class="analysis-grid">
            <el-card shadow="never" class="panel-card">
              <template #header><strong>邻接表（仅通车道路）</strong></template>
              <el-table :data="graphAnalysis.adjacencyRows" size="small" max-height="360">
                <el-table-column label="站点" min-width="160">
                  <template #default="{ row }">{{ siteName(row.siteNo) }}</template>
                </el-table-column>
                <el-table-column label="相邻站点" min-width="260">
                  <template #default="{ row }">
                    <span v-if="row.neighbors.length">{{ row.neighbors.map(siteName).join('、') }}</span>
                    <el-tag v-else size="small" type="info">无相邻站点</el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </el-card>

            <el-card shadow="never" class="panel-card">
              <template #header><strong>BFS / DFS 遍历结果</strong></template>
              <div class="traversal-block">
                <strong>BFS（队列逐层访问）</strong>
                <div class="traversal-list">
                  <el-tag v-for="(siteNo, index) in graphAnalysis.bfs" :key="`bfs-${siteNo}`" size="small">
                    {{ index + 1 }}. {{ siteName(siteNo) }}
                  </el-tag>
                  <span v-if="!graphAnalysis.bfs.length" class="muted">暂无站点</span>
                </div>
              </div>
              <div class="traversal-block">
                <strong>DFS（栈深入访问）</strong>
                <div class="traversal-list">
                  <el-tag v-for="(siteNo, index) in graphAnalysis.dfs" :key="`dfs-${siteNo}`" size="small" type="success">
                    {{ index + 1 }}. {{ siteName(siteNo) }}
                  </el-tag>
                  <span v-if="!graphAnalysis.dfs.length" class="muted">暂无站点</span>
                </div>
              </div>
              <div class="traversal-block">
                <strong>孤立站点</strong>
                <div class="traversal-list">
                  <el-tag v-for="siteNo in graphAnalysis.isolatedSites" :key="siteNo" size="small" type="danger">
                    {{ siteName(siteNo) }}
                  </el-tag>
                  <span v-if="!graphAnalysis.isolatedSites.length" class="muted">没有孤立站点</span>
                </div>
              </div>
            </el-card>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="运单哈希表" name="hash">
        <div class="tab-content" v-loading="loading">
          <el-alert
            type="info"
            :closable="false"
            title="哈希表以运单号为 Key，详情查询和插入平均为 O(1)；冲突采用拉链法，扩容 rehash 为 O(n)，装载因子超过 0.75 时桶数组翻倍。"
          />
          <div class="stat-grid analysis-stats">
            <StatCard label="运单数量" :value="hashMetrics.size ?? 0" icon="Tickets" tone="blue" />
            <StatCard label="桶数量" :value="hashMetrics.bucketCount ?? 0" :hint="`${hashMetrics.usedBuckets ?? 0} 个桶已使用`" icon="Grid" tone="purple" />
            <StatCard label="装载因子" :value="hashMetrics.loadFactor ?? 0" icon="DataAnalysis" tone="green" />
            <StatCard label="扩容次数" :value="hashMetrics.resizeCount ?? 0" icon="Sort" tone="orange" />
          </div>
          <el-card shadow="never" class="panel-card">
            <template #header><strong>生产 WaybillHashTable.inspectMetrics()</strong></template>
            <el-descriptions :column="3" border>
              <el-descriptions-item label="结构">{{ hashMetrics.structure || 'WaybillHashTable' }}</el-descriptions-item>
              <el-descriptions-item label="最大冲突链长">{{ hashMetrics.maxChainLength ?? 0 }}</el-descriptions-item>
              <el-descriptions-item label="冲突元素数">{{ hashMetrics.collisionEntries ?? 0 }}</el-descriptions-item>
            </el-descriptions>
          </el-card>
          <el-card shadow="never" class="panel-card">
            <template #header><strong>当前索引中的真实运单</strong></template>
            <el-table :data="waybills" size="small" max-height="420">
              <el-table-column prop="waybillNo" label="运单号（哈希 Key）" min-width="180" />
              <el-table-column prop="productName" label="商品" min-width="150" />
              <el-table-column label="状态" width="140">
                <template #default="{ row }">
                  <el-tag size="small" :type="WAYBILL_STATUS_TAG_MAP[row.status]?.type || 'info'">
                    {{ WAYBILL_STATUS_TAG_MAP[row.status]?.text || row.status }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="事件节点数" width="120">
                <template #default="{ row }">{{ row.trackingEvents?.length ?? 0 }}</template>
              </el-table-column>
              <template #empty><el-empty description="当前哈希索引为空" :image-size="80" /></template>
            </el-table>
          </el-card>
        </div>
      </el-tab-pane>

      <el-tab-pane label="物流双向链表" name="chain">
        <div class="tab-content">
          <el-alert
            type="info"
            :closable="false"
            title="双向链表适合按时间追加物流事件：尾部插入和尾删为 O(1)，正序/反向遍历为 O(n)。下方 prev/next 关系来自所选运单的实际事件顺序。"
          />
          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="card-header chain-header">
                <span>选择运单</span>
                <el-select
                  v-model="selectedWaybillNo"
                  filterable
                  placeholder="请选择运单"
                  style="width: 320px"
                  @change="loadTracking"
                >
                  <el-option
                    v-for="waybill in waybills"
                    :key="waybill.waybillNo"
                    :label="`${waybill.waybillNo} · ${waybill.productName}`"
                    :value="waybill.waybillNo"
                  />
                </el-select>
              </div>
            </template>
            <el-alert
              v-if="trackingError"
              type="error"
              show-icon
              :closable="false"
              :title="trackingError"
              class="tracking-error"
            />
            <div v-loading="trackingLoading">
              <TrackingChainVisualizer :events="trackingEvents" />
            </div>
          </el-card>
        </div>
      </el-tab-pane>

      <el-tab-pane label="栈与队列" name="stack-queue">
        <div class="tab-content" v-loading="loading">
          <el-alert
            type="info"
            :closable="false"
            title="道路撤销使用 LIFO 栈，push/pop/peek 为 O(1)；循环队列用于既有 BFS，入队/出队为 O(1)。这里只展示能取得的真实运行数据，不另建业务队列。"
          />
          <div class="stat-grid analysis-stats">
            <StatCard label="待撤销道路操作" :value="stackMetrics.pendingUndoCount ?? 0" icon="RefreshLeft" tone="orange" />
            <StatCard label="栈当前容量" :value="stackMetrics.capacity ?? 0" icon="Files" tone="purple" />
            <StatCard label="最大历史深度" :value="stackMetrics.maxHistory ?? 0" icon="Collection" tone="blue" />
          </div>
          <div class="analysis-grid">
            <el-card shadow="never" class="panel-card">
              <template #header><strong>道路撤销栈（栈顶 → 栈底）</strong></template>
              <el-table :data="pendingUndo" size="small" max-height="380">
                <el-table-column label="位置" width="90">
                  <template #default="{ $index }">{{ $index === 0 ? '栈顶' : `第 ${$index + 1} 层` }}</template>
                </el-table-column>
                <el-table-column prop="roadId" label="道路 ID" width="90" />
                <el-table-column label="站点" min-width="150">
                  <template #default="{ row }">{{ row.fromSiteNo }} ↔ {{ row.toSiteNo }}</template>
                </el-table-column>
                <el-table-column label="状态变化" width="120">
                  <template #default="{ row }">{{ row.previousStatus }} → {{ row.newStatus }}</template>
                </el-table-column>
                <el-table-column label="操作时间" width="150">
                  <template #default="{ row }">{{ formatDateTime(row.changedAt) }}</template>
                </el-table-column>
                <template #empty><el-empty description="当前没有待撤销道路操作" :image-size="80" /></template>
              </el-table>
            </el-card>
            <el-card shadow="never" class="panel-card">
              <template #header><strong>当前路网 BFS 出队次序</strong></template>
              <p class="queue-note">
                循环队列在后端 BFS 内局部创建，没有全局持久队列可读取。以下是与图标签页同一真实路网的出队结果，不伪造队列运行状态。
              </p>
              <div class="traversal-list queue-list">
                <el-tag v-for="(siteNo, index) in graphAnalysis.bfs" :key="`queue-${siteNo}`" size="small" effect="plain">
                  {{ index + 1 }}. {{ siteName(siteNo) }}
                </el-tag>
                <el-empty v-if="!graphAnalysis.bfs.length" description="暂无可出队站点" :image-size="80" />
              </div>
            </el-card>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.analysis-tabs {
  padding: 18px 20px 20px;
  border: 1px solid var(--app-border);
  background: #fff;
  box-shadow: var(--app-shadow);
}
.tab-content {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-top: 4px;
}
.analysis-stats {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.analysis-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(340px, 0.75fr);
  gap: 16px;
  align-items: start;
}
.header-hint,
.queue-note {
  margin-top: 5px;
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}
.traversal-block + .traversal-block {
  margin-top: 18px;
}
.traversal-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}
.muted {
  color: var(--app-text-tertiary);
}
.chain-header {
  flex-wrap: wrap;
}
.tracking-error {
  margin-bottom: 14px;
}
.queue-list {
  margin-top: 18px;
}
@media (max-width: 1180px) {
  .analysis-grid {
    grid-template-columns: 1fr;
  }
  .analysis-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 620px) {
  .analysis-stats {
    grid-template-columns: 1fr;
  }
}
</style>
