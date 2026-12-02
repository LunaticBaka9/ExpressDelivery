/**
 * 模块职责：配送规划场景编辑器状态——配送中心/商家选择、站点表、路网、车队与算法参数。
 *
 * 使用方式：
 *   const scenario = useScenarioEditor()
 *   scenario.applyReferenceData(centers, merchants)  // 用后端基础数据生成场景
 *   scenario.updateNode('M2', { weight: 25 })        // 编辑站点表
 *   scenario.scenarioInput.value                     // 传给 usePlanRunner.run(...)
 *
 * 依赖注入：可选 defaults 参数覆盖默认业务参数（车辆数、载重、商家默认重量等）。
 * 分层说明：本模块不含任何 UI 与网络请求，只维护编辑状态并调用领域工厂生成模型。
 */

import { computed, ref } from 'vue'
import { appConfig } from '../config/app-config.js'
import { MAX_VEHICLES } from '../features/plan/constants.js'
import { buildCompleteGraphEdges } from '../domain/plan/edge-factory.js'
import {
  buildVehicles,
  createVehicle,
  nextVehicleId,
} from '../domain/plan/vehicle-factory.js'
import {
  createCenterSite,
  createMerchantSite,
  hasCoordinate,
} from '../domain/plan/site-factory.js'

/**
 * @param {{ defaults?: object }} [options] 覆盖 appConfig.planDefaults 的业务默认值
 */
export function useScenarioEditor({ defaults } = {}) {
  const base = appConfig.planDefaults
  const settings = {
    ...base,
    ...(defaults ?? {}),
    environment: { ...base.environment, ...(defaults?.environment ?? {}) },
  }

  /** 场景节点（第一个为配送中心），字段与算法服务 NodeDTO 的 camelCase 版本一致 */
  const nodes = ref([])
  const edges = ref([])
  const vehicles = ref([])
  const centerNo = ref('')

  const algorithm = ref(settings.algorithm)
  const gaGenerations = ref(settings.gaGenerations)
  const saIterations = ref(settings.saIterations)
  const enablePrediction = ref(settings.enablePrediction)
  const environment = ref({ ...settings.environment })

  /** 后端基础数据快照与当前选择（用于切换中心时重建场景） */
  const reference = ref({ centers: [], merchants: [], centerId: null, merchantIds: [] })
  /** 当前场景是否来自内置示例数据 */
  const isSample = ref(false)

  const isLoaded = computed(() => nodes.value.length > 0)

  /** 汇总后的场景输入，供 plan-validator / plan-request 使用 */
  const scenarioInput = computed(() => ({
    centerNo: centerNo.value,
    nodes: nodes.value,
    edges: edges.value,
    vehicles: vehicles.value,
    algorithm: algorithm.value,
    environment: environment.value,
    enablePrediction: enablePrediction.value,
    gaGenerations: gaGenerations.value,
    saIterations: saIterations.value,
  }))

  /** 依据 reference 中已选的配送中心与商家重建节点、路网与车队 */
  function rebuild() {
    const state = reference.value
    const center = state.centers.find((item) => item.id === state.centerId)
    if (!center) {
      nodes.value = []
      edges.value = []
      vehicles.value = []
      centerNo.value = ''
      return
    }

    const selectedIds = new Set(state.merchantIds)
    const selectedMerchants = state.merchants.filter(
      (merchant) =>
        selectedIds.has(merchant.id) && hasCoordinate(merchant) && merchant.status !== 0,
    )

    const centerSite = createCenterSite(center)
    const sites = [
      centerSite,
      ...selectedMerchants.map((merchant) =>
        createMerchantSite(merchant, {
          defaultWeight: settings.merchantWeightKg,
          serviceMin: settings.merchantServiceMin,
        }),
      ),
    ]

    nodes.value = sites
    centerNo.value = centerSite.siteNo
    edges.value = buildCompleteGraphEdges(sites, {
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
    vehicles.value = buildVehicles({
      count: center.vehicleCount || settings.vehicleCount,
      maxLoad: center.defaultVehicleLoad || settings.vehicleMaxLoad,
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
  }

  /**
   * 使用后端基础数据初始化场景：默认选择第一个运营中的中心及其名下商家。
   * @param {object[]} centers 配送中心列表
   * @param {object[]} merchants 商家列表
   */
  function applyReferenceData(centers = [], merchants = []) {
    const centerList = Array.isArray(centers) ? centers : []
    const merchantList = Array.isArray(merchants) ? merchants : []
    const center = centerList.find((item) => item.status === 1) ?? centerList[0] ?? null

    reference.value = {
      centers: centerList,
      merchants: merchantList,
      centerId: center?.id ?? null,
      merchantIds: [],
    }
    isSample.value = false

    if (!center) {
      nodes.value = []
      edges.value = []
      vehicles.value = []
      centerNo.value = ''
      return
    }

    // 优先选择归属该中心（或未归属中心）且具备坐标的商家
    reference.value.merchantIds = merchantList
      .filter(
        (merchant) =>
          hasCoordinate(merchant) &&
          merchant.status !== 0 &&
          (merchant.centerId === null || merchant.centerId === undefined || merchant.centerId === center.id),
      )
      .map((merchant) => merchant.id)

    rebuild()
  }

  /** 切换配送中心：重新选择该中心名下商家并重建场景 */
  function selectCenter(centerId) {
    const state = reference.value
    state.centerId = centerId
    state.merchantIds = state.merchants
      .filter(
        (merchant) =>
          hasCoordinate(merchant) &&
          merchant.status !== 0 &&
          (merchant.centerId === null || merchant.centerId === undefined || merchant.centerId === centerId),
      )
      .map((merchant) => merchant.id)
    rebuild()
  }

  /** 更新选中的配送点集合 */
  function selectMerchants(merchantIds = []) {
    reference.value.merchantIds = [...merchantIds]
    rebuild()
  }

  /** 依据当前站点坐标重新生成全连接路网 */
  function regenerateEdges() {
    edges.value = buildCompleteGraphEdges(nodes.value, {
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
  }

  /** 编辑单个站点字段（重量、优先级、时间窗等） */
  function updateNode(siteNo, patch = {}) {
    const target = nodes.value.find((node) => node.siteNo === siteNo)
    if (!target) return
    Object.assign(target, patch)
  }

  /** 编辑某条路段字段（当前主要允许调整距离） */
  function updateEdge(index, patch = {}) {
    const target = edges.value[index]
    if (!target) return
    Object.assign(target, patch)
  }

  /** 编辑某辆车的载重 / 速度 */
  function updateVehicle(index, patch = {}) {
    const target = vehicles.value[index]
    if (!target) return
    Object.assign(target, patch)
  }

  /** 新增车辆（受最大车辆数限制） */
  function addVehicle() {
    if (vehicles.value.length >= MAX_VEHICLES) return
    vehicles.value = [
      ...vehicles.value,
      createVehicle({
        vehicleId: nextVehicleId(vehicles.value),
        maxLoad: settings.vehicleMaxLoad,
        speedKmPerMin: settings.vehicleSpeedKmPerMin,
      }),
    ]
  }

  /** 删除车辆（至少保留一辆） */
  function removeVehicle(index) {
    if (vehicles.value.length <= 1) return
    vehicles.value = vehicles.value.filter((_, itemIndex) => itemIndex !== index)
  }

  /** 清空场景（保留算法参数） */
  function reset() {
    nodes.value = []
    edges.value = []
    vehicles.value = []
    centerNo.value = ''
    isSample.value = false
    reference.value = { centers: [], merchants: [], centerId: null, merchantIds: [] }
  }

  /**
   * 应用内置示例场景（用于后端无数据时的演示）。
   * @param {{ centerNo: string, nodes: object[], edges: object[], vehicles: object[], environment?: object, algorithm?: string }} sample
   */
  function applySample(sample) {
    if (!sample) return
    centerNo.value = sample.centerNo
    nodes.value = (sample.nodes ?? []).map((node) => ({ ...node }))
    edges.value = (sample.edges ?? []).map((edge) => ({ ...edge }))
    vehicles.value = (sample.vehicles ?? []).map((vehicle) => ({ ...vehicle }))
    if (sample.environment) environment.value = { ...environment.value, ...sample.environment }
    if (sample.algorithm) algorithm.value = sample.algorithm
    isSample.value = true
    reference.value = { ...reference.value, centerId: null, merchantIds: [] }
  }

  return {
    // 状态
    nodes,
    edges,
    vehicles,
    centerNo,
    algorithm,
    gaGenerations,
    saIterations,
    enablePrediction,
    environment,
    reference,
    isSample,
    isLoaded,
    scenarioInput,
    // 行为
    applyReferenceData,
    selectCenter,
    selectMerchants,
    regenerateEdges,
    updateNode,
    updateEdge,
    updateVehicle,
    addVehicle,
    removeVehicle,
    reset,
    applySample,
  }
}
