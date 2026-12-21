<!--
  模块职责：配送规划工作台——装配场景选择器、调度策略与运力参数、配送站点（HH:mm 时间窗）、配送路网（拓扑+邻接矩阵）、最短路径查询与结果展示。
-->
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, RefreshLeft } from '@element-plus/icons-vue'
import { useServices } from '../composables/use-services.js'
import { useReferenceData } from '../composables/use-reference-data.js'
import { useScenarioEditor } from '../composables/use-scenario-editor.js'
import { usePlanRunner } from '../composables/use-plan-runner.js'
import { usePathSearch } from '../composables/use-path-search.js'
import { useLayoutScroll } from '../composables/use-layout-scroll.js'
import { createSampleScenario } from '../features/plan/sample-scenario.js'
import {
  analyzeUndirectedConnectivity,
  getNodeDemand,
  isDeliveryTask,
} from '../domain/plan/plan-validator.js'
import { formatDistance } from '../utils/formatters.js'
import HelpTip from '../components/common/HelpTip.vue'
import ReferenceSelector from '../components/plan/ReferenceSelector.vue'
import AlgorithmSettings from '../components/plan/AlgorithmSettings.vue'
import NodeTableEditor from '../components/plan/NodeTableEditor.vue'
import EdgeTableEditor from '../components/plan/EdgeTableEditor.vue'
import PathSearchPanel from '../components/plan/PathSearchPanel.vue'
import PlanResultPanel from '../components/plan/PlanResultPanel.vue'

const services = useServices()
const scrollToTop = useLayoutScroll()

/** 基础参考数据（中心 / 商家 / 商品 / 道路），供场景导入使用 */
const {
  centers,
  merchants,
  roads,
  loading: referenceLoading,
  error: referenceError,
  load: loadReference,
} = useReferenceData({
  centersApi: services.centers,
  merchantsApi: services.merchants,
  productsApi: services.products,
  roadsApi: services.roads,
})

/** 场景编辑状态与行为 */
const scenario = useScenarioEditor()
const {
  nodes,
  edges,
  centerNo,
  maxCapacity,
  vehicleSpeed,
  algorithm,
  gaGenerations,
  saIterations,
  enablePrediction,
  environment,
  reference: scenarioReference,
  isSample,
  scenarioInput,
  applyReferenceData,
  selectCenter,
  selectMerchants,
  regenerateEdges,
  addEdge,
  removeEdge,
  updateNode,
  updateEdge,
  reset: resetScenario,
  applySample,
} = scenario

/** 规划运行器与最短路径搜索器 */
const {
  result,
  loading: running,
  adjusting,
  error: runError,
  validationErrors,
  warnings,
  summary,
  run,
  adjustRoute,
} = usePlanRunner({ planApi: services.plan })

const {
  result: searchResult,
  loading: searching,
  error: searchError,
  search: runPathSearch,
} = usePathSearch({ planApi: services.plan })

const activeTab = ref('config')

watch(activeTab, () => scrollToTop())

const deliveryTaskNodes = computed(() => (
  nodes.value.filter((node) => isDeliveryTask(node, centerNo.value))
))
const deliveryCount = computed(() => deliveryTaskNodes.value.length)
const totalDemand = computed(() => (
  deliveryTaskNodes.value.reduce((sum, node) => sum + getNodeDemand(node), 0)
))
const totalWeight = computed(() => (
  deliveryTaskNodes.value.reduce((sum, node) => sum + Number(node.weight || 0), 0)
))
const hasOverweightStop = computed(() =>
  deliveryTaskNodes.value.some((node) => Number(node.weight || 0) > Number(maxCapacity.value || 0)),
)
const connectivity = computed(() =>
  analyzeUndirectedConnectivity(nodes.value, edges.value, centerNo.value),
)

async function loadReferenceData() {
  const response = await loadReference()
  if (response.ok) {
    applyReferenceData(centers.value, merchants.value, roads.value)
  }
}

onMounted(loadReferenceData)

function handleCenterChange(centerId) {
  selectCenter(centerId)
}

function handleMerchantsChange(merchantIds) {
  selectMerchants(merchantIds)
}

function handleSample() {
  applySample(createSampleScenario())
  activeTab.value = 'config'
  ElMessage.success('已加载示例场景：1 个配送中心 + 8 个配送点')
}

function handleRegenerateEdges() {
  regenerateEdges()
  ElMessage.success('已按站点坐标重新生成稀疏双向无向路网')
}

function handleAddEdge(payload) {
  const res = addEdge(payload)
  if (!res.ok) {
    ElMessage.warning(res.message)
    return
  }
  ElMessage.success(`已添加双向无向道路 ${payload.fromNo} ↔ ${payload.toNo}`)
}

function handleRemoveEdge(index) {
  removeEdge(index)
  ElMessage.info('已移除该条道路')
}

function handleReset() {
  resetScenario()
  ElMessage.info('场景已清空，可重新导入数据或加载示例场景')
}

async function handleRun() {
  const response = await run(scenarioInput.value)
  if (response.ok) {
    ElMessage.success(`规划完成：生成 ${summary.value?.routeCount ?? 0} 条配送路线`)
    activeTab.value = 'result'
    return
  }
  if (response.validationErrors?.length) {
    ElMessage.warning(`场景校验未通过：${response.validationErrors[0]}`)
    scrollToTop()
    return
  }
  ElMessage.error(response.error?.message || '规划运行失败')
  scrollToTop()
}

async function handleAdjustRoute(adjustPayload) {
  const response = await adjustRoute(scenarioInput.value, adjustPayload)
  if (response.ok) {
    ElMessage.success(`路线已更新：总里程 ${formatDistance(summary.value?.totalDistance ?? 0)}`)
    return
  }
  ElMessage.error(response.error?.message || '路线调整失败')
}

async function handleSearch(payload) {
  const response = await runPathSearch({
    nodes: nodes.value,
    edges: edges.value,
    ...payload,
  })
  if (!response.ok) {
    if (response.validationErrors?.length) {
      ElMessage.warning(response.validationErrors[0])
    } else {
      ElMessage.error(response.error?.message || '路径搜索失败')
    }
    return
  }
  if (response.data?.reachable) {
    ElMessage.success(`最短路径长度 ${formatDistance(response.data.totalDistance)}`)
  } else {
    ElMessage.warning('起点与终点在当前路网中不可达')
  }
}
</script>

<template>
  <div class="page-stack">
    <el-tabs v-model="activeTab" class="plan-tabs">
      <el-tab-pane label="① 场景与参数" name="config">
        <div class="config-alerts" v-if="validationErrors.length || warnings.length || runError">
          <el-alert
            v-if="validationErrors.length"
            type="warning"
            show-icon
            :closable="false"
            :title="`场景校验未通过（${validationErrors.length} 项）`"
          >
            <ul class="message-list">
              <li v-for="(message, index) in validationErrors" :key="index">{{ message }}</li>
            </ul>
          </el-alert>

          <el-alert
            v-if="warnings.length"
            type="info"
            show-icon
            :closable="false"
            title="运行提示"
          >
            <ul class="message-list">
              <li v-for="(message, index) in warnings" :key="index">{{ message }}</li>
            </ul>
          </el-alert>

          <el-alert
            v-if="runError"
            type="error"
            show-icon
            :closable="false"
            :title="runError.message"
            description="服务暂不可用，请确认后台调度服务已正常启动后重试。"
          />
        </div>

        <div class="config-grid">
          <ReferenceSelector
            :centers="centers"
            :merchants="merchants"
            :center-id="scenarioReference.centerId"
            :merchant-ids="scenarioReference.merchantIds"
            :loading="referenceLoading"
            :error="referenceError"
            :sample-mode="isSample"
            @update:center-id="handleCenterChange"
            @update:merchant-ids="handleMerchantsChange"
            @reload="loadReferenceData"
            @apply-sample="handleSample"
          />

          <AlgorithmSettings
            v-model:algorithm="algorithm"
            v-model:gaGenerations="gaGenerations"
            v-model:saIterations="saIterations"
            v-model:maxCapacity="maxCapacity"
            v-model:vehicleSpeed="vehicleSpeed"
            v-model:environment="environment"
            v-model:enablePrediction="enablePrediction"
          />
        </div>

        <el-card shadow="never" class="panel-card section-card">
          <template #header>
            <div class="card-header">
              <span class="card-header__title">
                ③ 配送站点
                <HelpTip
                  content="重量单位为 kg；最早/最晚到达以 HH:mm 选择，提交规划时自动换算为当日分钟数（0~1440）。配送中心行不可编辑重量、优先级与时间窗。"
                  :max-width="300"
                />
              </span>
              <span class="card-header__meta">
                路网站点 {{ nodes.length }} · 实际配送 {{ deliveryCount }} · 总需求 {{ totalDemand }} 件 · 有效总货重 {{ totalWeight.toFixed(1) }} kg
              </span>
            </div>
          </template>
          <NodeTableEditor :nodes="nodes" @update-node="({ siteNo, patch }) => updateNode(siteNo, patch)" />
        </el-card>

        <el-card shadow="never" class="panel-card section-card">
          <template #header>
            <div class="card-header">
              <span class="card-header__title">
                ④ 配送路网
                <HelpTip
                  content="道路默认双向通行；关闭「通车状态」或在拓扑预览中点击连线即可切换封路断开，最短路径与配送规划将自动绕行或提示不可达。支持查看对称邻接矩阵。"
                  :max-width="320"
                />
              </span>
              <span class="card-header__meta">
                通车 {{ connectivity.openEdgeCount }} 条 · 封路 {{ connectivity.closedEdgeCount }} 条
              </span>
            </div>
          </template>
          <EdgeTableEditor
            :edges="edges"
            :nodes="nodes"
            :connectivity="connectivity"
            @update-edge="({ index, patch }) => updateEdge(index, patch)"
            @add-edge="handleAddEdge"
            @remove-edge="handleRemoveEdge"
            @regenerate="handleRegenerateEdges"
          />
        </el-card>

        <!-- 吸底操作栏 -->
        <div class="sticky-action-bar">
          <div class="action-bar__info">
            <el-tag type="info" effect="plain">中心：{{ centerNo || '未选择' }}</el-tag>
            <el-tag type="info" effect="plain">配送点 {{ deliveryCount }}</el-tag>
            <el-tag type="info" effect="plain">需求 {{ totalDemand }} 件</el-tag>
            <el-tag type="info" effect="plain">路段 {{ edges.length }}</el-tag>
            <el-tag type="info" effect="plain">单车上限 {{ Number(maxCapacity || 0).toFixed(0) }} kg</el-tag>
            <el-tag type="info" effect="plain">均速 {{ Number(vehicleSpeed || 0).toFixed(2) }} km/min</el-tag>
            <el-tag :type="hasOverweightStop ? 'danger' : 'success'" effect="light">
              有效总货重 {{ totalWeight.toFixed(1) }} kg
            </el-tag>
            <el-tag
              v-if="nodes.length > 1 && !connectivity.connected"
              type="danger"
              effect="light"
            >
              路网未连通（不可达 {{ connectivity.unreachableSites.length }} 站）
            </el-tag>
            <el-tag
              v-if="validationErrors.length"
              type="warning"
              effect="dark"
              class="clickable-tag"
              @click="scrollToTop"
            >
              校验未通过 {{ validationErrors.length }} 项 ↑
            </el-tag>
          </div>
          <div class="action-bar__actions">
            <el-button :icon="RefreshLeft" @click="handleReset">重置场景</el-button>
            <el-button
              type="primary"
              :icon="MagicStick"
              :loading="running"
              @click="handleRun"
            >
              运行配送规划
            </el-button>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="② 最短路径" name="search">
        <PathSearchPanel
          :nodes="nodes"
          :edges="edges"
          :loading="searching"
          :result="searchResult"
          :error="searchError"
          @search="handleSearch"
        />
      </el-tab-pane>

      <el-tab-pane label="③ 规划结果" name="result">
        <PlanResultPanel
          :result="result"
          :nodes="nodes"
          :edges="edges"
          :loading="running"
          :adjusting="adjusting"
          @adjust-route="handleAdjustRoute"
        />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.plan-tabs :deep(.el-tabs__header) {
  margin-bottom: 16px;
}
.plan-tabs :deep(.el-tabs__content) {
  overflow: visible;
}
.plan-tabs :deep(.el-tabs__item) {
  font-weight: 500;
}
.config-alerts {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 16px;
}
.config-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}
.section-card {
  margin-bottom: 16px;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}
.card-header__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.card-header__meta {
  font-size: 12px;
  font-weight: 400;
  color: var(--app-text-tertiary);
}
.message-list {
  margin: 6px 0 0;
  padding-left: 18px;
  font-size: 12.5px;
  line-height: 1.8;
}
.sticky-action-bar {
  position: sticky;
  bottom: 0;
  z-index: 25;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 20px;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(8px);
  border: 1px solid var(--app-border);
  box-shadow: 0 -4px 16px rgba(15, 23, 42, 0.08);
}
.action-bar__info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.action-bar__actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.clickable-tag {
  cursor: pointer;
}
@media (max-width: 1100px) {
  .config-grid {
    grid-template-columns: 1fr;
  }
}
</style>
