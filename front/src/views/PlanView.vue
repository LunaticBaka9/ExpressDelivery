<!--
  模块职责：配送规划工作台——装配场景编辑器、算法参数、路径搜索与结果展示。
  使用方式：由路由 /plan 渲染。
  数据链路（严格分层）：
    services（注入）-> useReferenceData（数据加载）
    -> useScenarioEditor（场景状态 + 领域工厂）
    -> usePlanRunner / usePathSearch（校验 + 请求 + 结果归一化）
    -> PlanResultPanel / PathSearchPanel（展示）
  本页面只做组件编排与交互提示，不直接写接口地址、不内嵌算法逻辑。
-->
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import { useServices } from '../composables/use-services.js'
import { useReferenceData } from '../composables/use-reference-data.js'
import { useScenarioEditor } from '../composables/use-scenario-editor.js'
import { usePlanRunner } from '../composables/use-plan-runner.js'
import { usePathSearch } from '../composables/use-path-search.js'
import { useLayoutScroll } from '../composables/use-layout-scroll.js'
import { createSampleScenario } from '../features/plan/sample-scenario.js'
import { analyzeUndirectedConnectivity } from '../domain/plan/plan-validator.js'
import { formatDistance } from '../utils/formatters.js'
import ReferenceSelector from '../components/plan/ReferenceSelector.vue'
import AlgorithmSettings from '../components/plan/AlgorithmSettings.vue'
import NodeTableEditor from '../components/plan/NodeTableEditor.vue'
import VehicleEditor from '../components/plan/VehicleEditor.vue'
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
  vehicles,
  centerNo,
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
  updateVehicle,
  addVehicle,
  removeVehicle,
  reset: resetScenario,
  applySample,
} = scenario

/** 规划运行器与最短路径搜索器（注入 services.plan） */
const {
  result,
  loading: running,
  error: runError,
  validationErrors,
  warnings,
  summary,
  run,
} = usePlanRunner({ planApi: services.plan })

const {
  result: searchResult,
  loading: searching,
  error: searchError,
  search: runPathSearch,
} = usePathSearch({ planApi: services.plan })

const activeTab = ref('config')

// 页签切换（包括运行完成后自动跳到结果页）时回到顶部，避免继承上一页签的滚动位置
watch(activeTab, () => scrollToTop())

/** 简单派生统计（纯展示用途） */
const deliveryCount = computed(() => Math.max(0, nodes.value.length - 1))
const totalWeight = computed(() =>
  nodes.value
    .filter((node) => node.siteType !== 'CENTER')
    .reduce((sum, node) => sum + Number(node.weight || 0), 0),
)
const totalCapacity = computed(() =>
  vehicles.value.reduce((sum, vehicle) => sum + Number(vehicle.maxLoad || 0), 0),
)
const connectivity = computed(() =>
  analyzeUndirectedConnectivity(nodes.value, edges.value, centerNo.value),
)

/** 拉取基础数据成功后自动生成场景 */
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

/** 载入内置示例场景（后端无数据时也可体验完整流程） */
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

/** 运行配送规划：校验 -> 请求算法 -> 归一化 -> 切到结果页 */
async function handleRun() {
  const response = await run(scenarioInput.value)
  if (response.ok) {
    ElMessage.success(`规划完成：生成 ${summary.value?.routeCount ?? 0} 条配送路线`)
    activeTab.value = 'result'
    return
  }
  if (response.validationErrors?.length) {
    ElMessage.warning(`场景校验未通过：${response.validationErrors[0]}`)
    return
  }
  ElMessage.error(response.error?.message || '规划运行失败')
}

/** 最短路径搜索 */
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

function handleVehicleUpdate({ index, patch }) {
  updateVehicle(index, patch)
}
</script>

<template>
  <div class="page-stack">
    <el-tabs v-model="activeTab" class="plan-tabs">
      <el-tab-pane label="① 场景与参数" name="config">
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
            v-model:environment="environment"
            v-model:enablePrediction="enablePrediction"
          />
        </div>

        <el-card shadow="never" class="panel-card">
          <template #header>
            <div class="card-header">
              <span>③ 配送站点</span>
              <span class="card-header__hint">
                重量单位 kg，时间单位为「当日分钟数」；配送中心行不可编辑重量与优先级
              </span>
            </div>
          </template>
          <NodeTableEditor :nodes="nodes" @update-node="({ siteNo, patch }) => updateNode(siteNo, patch)" />
        </el-card>

        <el-row :gutter="16">
          <el-col :xs="24" :lg="13">
            <el-card shadow="never" class="panel-card">
              <template #header>
                <div class="card-header">
                  <span>④ 配送车队</span>
                  <span class="card-header__hint">载重约束由规则引擎校验</span>
                </div>
              </template>
              <VehicleEditor
                :vehicles="vehicles"
                @update-vehicle="handleVehicleUpdate"
                @add="addVehicle"
                @remove="removeVehicle"
              />
            </el-card>
          </el-col>
          <el-col :xs="24" :lg="11">
            <el-card shadow="never" class="panel-card">
              <template #header>
                <div class="card-header">
                  <span>⑤ 双向无向路网</span>
                  <span class="card-header__hint">支持通车/封路切换与自定义道路</span>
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
          </el-col>
        </el-row>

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
          description="请确认 Spring Boot 后端（8080）与 Python 算法服务（8000）已启动。"
        />

        <el-card shadow="never" class="panel-card action-bar">
          <div class="action-bar__info">
            <el-tag type="info" effect="plain">中心：{{ centerNo || '未选择' }}</el-tag>
            <el-tag type="info" effect="plain">配送点 {{ deliveryCount }}</el-tag>
            <el-tag type="info" effect="plain">路段 {{ edges.length }}</el-tag>
            <el-tag type="info" effect="plain">车辆 {{ vehicles.length }}</el-tag>
            <el-tag :type="totalWeight > totalCapacity ? 'danger' : 'success'" effect="light">
              总重 {{ totalWeight.toFixed(1) }} / 运力 {{ totalCapacity.toFixed(1) }} kg
            </el-tag>
          </div>
          <div class="action-bar__actions">
            <el-button @click="handleReset">重置场景</el-button>
            <el-button
              type="primary"
              size="large"
              :icon="MagicStick"
              :loading="running"
              @click="handleRun"
            >
              运行配送规划
            </el-button>
          </div>
        </el-card>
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
        <PlanResultPanel :result="result" :nodes="nodes" :edges="edges" :loading="running" />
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
.config-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}
.el-row {
  margin-bottom: 0;
}
.el-row + .el-card,
.el-card + .el-row {
  margin-top: 16px;
}
.el-row .el-col {
  margin-bottom: 16px;
}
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
.message-list {
  margin: 6px 0 0;
  padding-left: 18px;
  font-size: 12.5px;
  line-height: 1.8;
}
.action-bar :deep(.el-card__body) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.action-bar__info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.action-bar__actions {
  display: flex;
  gap: 10px;
}
@media (max-width: 1100px) {
  .config-grid {
    grid-template-columns: 1fr;
  }
}
</style>
