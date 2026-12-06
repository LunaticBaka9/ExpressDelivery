/**
 * 模块职责：配送规划场景编辑器状态——配送中心/商家选择、站点表、纯双向无向路网、车队与算法参数。
 */

import { computed, ref } from 'vue'
import { appConfig } from '../config/app-config.js'
import { MAX_VEHICLES } from '../features/plan/constants.js'
import {
  buildSparseRoadNetworkEdges,
  computeEuclideanDistance,
  createRoadEdge,
  undirectedEdgeKey,
} from '../domain/plan/edge-factory.js'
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

export function useScenarioEditor({ defaults } = {}) {
  const base = appConfig.planDefaults
  const settings = {
    ...base,
    ...(defaults ?? {}),
    environment: { ...base.environment, ...(defaults?.environment ?? {}) },
  }

  const nodes = ref([])
  const edges = ref([])
  const vehicles = ref([])
  const centerNo = ref('')

  const algorithm = ref(settings.algorithm)
  const gaGenerations = ref(settings.gaGenerations)
  const saIterations = ref(settings.saIterations)
  const enablePrediction = ref(settings.enablePrediction)
  const environment = ref({ ...settings.environment })

  const reference = ref({ centers: [], merchants: [], roads: [], centerId: null, merchantIds: [] })
  const isSample = ref(false)

  const isLoaded = computed(() => nodes.value.length > 0)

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

  function resolvePersistedOrSparseEdges(centerId, sites) {
    const siteSet = new Set(sites.map((s) => s.siteNo))
    const persisted = (reference.value.roads ?? []).filter(
      (r) =>
        (r.centerId === null || r.centerId === undefined || r.centerId === centerId) &&
        siteSet.has(r.fromSiteNo) &&
        siteSet.has(r.toSiteNo) &&
        r.fromSiteNo !== r.toSiteNo,
    )
    if (persisted.length > 0) {
      const seen = new Set()
      const mapped = []
      for (const r of persisted) {
        const key = undirectedEdgeKey(r.fromSiteNo, r.toSiteNo)
        if (seen.has(key)) continue
        seen.add(key)
        mapped.push(
          createRoadEdge({
            id: r.id ?? null,
            fromNo: r.fromSiteNo,
            toNo: r.toSiteNo,
            distance: r.distance,
            baseTimeMin: r.baseTimeMin,
            status: r.status ?? 1,
            speedKmPerMin: settings.vehicleSpeedKmPerMin,
            roadLevel: r.roadLevel || 'NORMAL',
            trafficFactor: r.trafficFactor ?? 1.0,
          }),
        )
      }
      return mapped
    }
    return buildSparseRoadNetworkEdges(sites, {
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
  }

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
    edges.value = resolvePersistedOrSparseEdges(center.id, sites)
    vehicles.value = buildVehicles({
      count: center.vehicleCount || settings.vehicleCount,
      maxLoad: center.defaultVehicleLoad || settings.vehicleMaxLoad,
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
  }

  function applyReferenceData(centers = [], merchants = [], roads = []) {
    const centerList = Array.isArray(centers) ? centers : []
    const merchantList = Array.isArray(merchants) ? merchants : []
    const roadList = Array.isArray(roads) ? roads : []
    const center = centerList.find((item) => item.status === 1) ?? centerList[0] ?? null

    reference.value = {
      centers: centerList,
      merchants: merchantList,
      roads: roadList,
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

  function selectMerchants(merchantIds = []) {
    reference.value.merchantIds = [...merchantIds]
    rebuild()
  }

  /** 依据当前站点坐标重新生成稀疏双向无向路网（非全连接） */
  function regenerateEdges() {
    edges.value = buildSparseRoadNetworkEdges(nodes.value, {
      speedKmPerMin: settings.vehicleSpeedKmPerMin,
    })
  }

  /** 新增一条双向无向道路，若无向边已存在则拒绝重复添加 */
  function addEdge({ fromNo, toNo, distance, status = 1 } = {}) {
    if (!fromNo || !toNo || fromNo === toNo) {
      return { ok: false, message: '请选择两个不同的站点' }
    }
    const key = undirectedEdgeKey(fromNo, toNo)
    if (edges.value.some((e) => undirectedEdgeKey(e.fromNo, e.toNo) === key)) {
      return { ok: false, message: `无向道路 ${fromNo} <-> ${toNo} 已存在` }
    }
    const nodeMap = new Map(nodes.value.map((n) => [n.siteNo, n]))
    const u = nodeMap.get(fromNo)
    const v = nodeMap.get(toNo)
    const dist =
      Number(distance) > 0
        ? Number(distance)
        : u && v
          ? Math.max(0.5, computeEuclideanDistance(u, v))
          : 1.0

    edges.value = [
      ...edges.value,
      createRoadEdge({
        fromNo,
        toNo,
        distance: dist,
        status,
        speedKmPerMin: settings.vehicleSpeedKmPerMin,
      }),
    ]
    return { ok: true }
  }

  function removeEdge(index) {
    edges.value = edges.value.filter((_, itemIndex) => itemIndex !== index)
  }

  function updateNode(siteNo, patch = {}) {
    const target = nodes.value.find((node) => node.siteNo === siteNo)
    if (!target) return
    Object.assign(target, patch)
  }

  function updateEdge(index, patch = {}) {
    const target = edges.value[index]
    if (!target) return
    Object.assign(target, { ...patch, bidirectional: true })
    if (patch.distance !== undefined && patch.baseTimeMin === undefined && Number(patch.distance) > 0) {
      const speed = settings.vehicleSpeedKmPerMin > 0 ? settings.vehicleSpeedKmPerMin : 0.5
      target.baseTimeMin = Math.round((Number(patch.distance) / speed) * 100) / 100
    }
  }

  function updateVehicle(index, patch = {}) {
    const target = vehicles.value[index]
    if (!target) return
    Object.assign(target, patch)
  }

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

  function removeVehicle(index) {
    if (vehicles.value.length <= 1) return
    vehicles.value = vehicles.value.filter((_, itemIndex) => itemIndex !== index)
  }

  function reset() {
    nodes.value = []
    edges.value = []
    vehicles.value = []
    centerNo.value = ''
    isSample.value = false
    reference.value = { centers: [], merchants: [], roads: [], centerId: null, merchantIds: [] }
  }

  function applySample(sample) {
    if (!sample) return
    centerNo.value = sample.centerNo
    nodes.value = (sample.nodes ?? []).map((node) => ({ ...node }))
    edges.value = (sample.edges ?? []).map((edge) => ({ ...edge, bidirectional: true }))
    vehicles.value = (sample.vehicles ?? []).map((vehicle) => ({ ...vehicle }))
    if (sample.environment) environment.value = { ...environment.value, ...sample.environment }
    if (sample.algorithm) algorithm.value = sample.algorithm
    isSample.value = true
    reference.value = { ...reference.value, centerId: null, merchantIds: [] }
  }

  return {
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
    reset,
    applySample,
  }
}
