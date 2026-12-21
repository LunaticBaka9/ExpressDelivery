<!--
  模块职责：单车配送路线卡片——展示完整停靠链路（含累计载重、分段/累计里程、到达时间）并支持临时插单、撤单与顺序调整。
-->
<script setup>
import { computed, ref } from 'vue'
import { ArrowDown, ArrowUp, Delete, Plus } from '@element-plus/icons-vue'
import { PRIORITY_TAG_MAP } from '../../features/shared/enums.js'
import { formatClock, formatDistance, formatNumber } from '../../utils/formatters.js'
import { getNodeDemand } from '../../domain/plan/plan-validator.js'

const props = defineProps({
  route: { type: Object, required: true },
  nodes: { type: Array, default: () => [] },
  color: { type: String, default: '#2563eb' },
  adjusting: { type: Boolean, default: false },
})

const emit = defineEmits(['adjust'])

const showInsertBar = ref(false)
const insertSiteNo = ref('')
const insertAfterNo = ref('')

const nodeMap = computed(() => new Map(props.nodes.map((node) => [node.siteNo, node])))

/** 完整停靠链（优先使用后端返回的 stopChain，否则按 stopSequence 兜底） */
const chainNodes = computed(() => {
  if (Array.isArray(props.route.stopChain) && props.route.stopChain.length > 0) {
    return props.route.stopChain
  }
  const seq = props.route.stopSequence ?? []
  return seq.map((siteNo, index) => {
    const node = nodeMap.value.get(siteNo)
    return {
      orderIndex: index,
      siteNo,
      siteName: node?.siteName ?? siteNo,
      siteType: index === 0 || index === seq.length - 1 ? 'CENTER' : node?.siteType ?? 'DELIVERY_POINT',
      prevSiteNo: index > 0 ? seq[index - 1] : null,
      nextSiteNo: index < seq.length - 1 ? seq[index + 1] : null,
      weight: node?.weight ?? 0,
      priority: node?.priority ?? 1,
      legDistance: 0,
      cumulativeDistance: 0,
      cumulativeLoad: 0,
      arrivalTimeMin: props.route.arrivalTimes?.[siteNo],
    }
  })
})

/** 中间配送停靠点（不含首尾配送中心） */
const deliveryStops = computed(() => {
  const list = chainNodes.value
  if (list.length <= 2) return []
  return list.slice(1, list.length - 1)
})

const startNode = computed(() => chainNodes.value[0] ?? null)
const endNode = computed(() =>
  chainNodes.value.length > 1 ? chainNodes.value[chainNodes.value.length - 1] : null,
)

/** 当前场景中尚未在本车停靠的配送点，供临时插单选择 */
const availableInsertSites = computed(() => {
  const existing = new Set(deliveryStops.value.map((s) => s.siteNo))
  return props.nodes.filter((node) => (
    node.siteType !== 'CENTER' && getNodeDemand(node) > 0 && !existing.has(node.siteNo)
  ))
})

/** 允许作为“插在其后”的锚点选项（出发中心 + 本车已有配送点） */
const insertAnchorOptions = computed(() => {
  const options = []
  if (startNode.value) {
    options.push({
      label: `出发后首位（${startNode.value.siteName} 之后）`,
      value: startNode.value.siteNo,
    })
  }
  for (const stop of deliveryStops.value) {
    options.push({
      label: `${stop.siteName} (${stop.siteNo}) 之后`,
      value: stop.siteNo,
    })
  }
  return options
})

const fullPathLabel = computed(() => {
  const full = props.route.fullPath ?? []
  if (!full.length) return ''
  return full.map((siteNo) => `${nodeMap.value.get(siteNo)?.siteName ?? siteNo}(${siteNo})`).join(' → ')
})

const hasTransit = computed(
  () => (props.route.fullPath?.length ?? 0) > (props.route.stopSequence?.length ?? 0),
)

function toggleInsertBar() {
  showInsertBar.value = !showInsertBar.value
  if (showInsertBar.value) {
    insertSiteNo.value = availableInsertSites.value[0]?.siteNo ?? ''
    insertAfterNo.value = insertAnchorOptions.value[0]?.value ?? ''
  }
}

function submitInsert() {
  if (!insertSiteNo.value || !insertAfterNo.value) return
  emit('adjust', {
    targetVehicleId: props.route.vehicleId,
    operation: 'INSERT_AFTER',
    siteNo: insertSiteNo.value,
    anchorSiteNo: insertAfterNo.value,
  })
  showInsertBar.value = false
}

function emitStopAction(operation, siteNo) {
  emit('adjust', {
    targetVehicleId: props.route.vehicleId,
    operation,
    siteNo,
  })
}
</script>

<template>
  <div class="route-card" :style="{ borderTopColor: color }">
    <div class="route-card__header">
      <div class="route-card__title">
        <span class="route-card__dot" :style="{ background: color }"></span>
        <strong>{{ route.vehicleId }}</strong>
        <el-tag size="small" effect="plain">{{ deliveryStops.length }} 个配送点</el-tag>
        <el-tag v-if="hasTransit" size="small" type="warning" effect="light">含中转路段</el-tag>
      </div>
      <div class="route-card__header-right">
        <div class="route-card__metrics">
          <span>载重 <strong>{{ formatNumber(route.totalLoad, 1) }}</strong> kg</span>
          <span>里程 <strong>{{ formatDistance(route.totalDistance) }}</strong></span>
          <span>返仓 <strong>{{ formatClock(route.totalTimeMin) }}</strong></span>
        </div>
        <el-button
          v-if="availableInsertSites.length"
          size="small"
          plain
          type="primary"
          :icon="Plus"
          :disabled="adjusting"
          @click="toggleInsertBar"
        >
          临时插单
        </el-button>
      </div>
    </div>

    <div v-if="showInsertBar" class="insert-bar">
      <el-select
        v-model="insertSiteNo"
        size="small"
        placeholder="选择插入站点"
        style="width: 155px"
      >
        <el-option
          v-for="site in availableInsertSites"
          :key="site.siteNo"
          :label="`${site.siteName} (${site.siteNo})`"
          :value="site.siteNo"
        />
      </el-select>
      <el-select
        v-model="insertAfterNo"
        size="small"
        placeholder="插入位置"
        style="width: 195px"
      >
        <el-option
          v-for="opt in insertAnchorOptions"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <el-button size="small" type="primary" :loading="adjusting" @click="submitInsert">
        确认插单
      </el-button>
      <el-button size="small" @click="showInsertBar = false">取消</el-button>
    </div>

    <div v-if="fullPathLabel" class="route-card__full-path">
      <span class="route-card__full-path-label">完整通行路线：</span>
      <span class="route-card__full-path-text">{{ fullPathLabel }}</span>
    </div>

    <div v-if="chainNodes.length" class="route-card__chain">
      <!-- 出发中心 -->
      <div v-if="startNode" class="chain-anchor">
        <el-tag size="small" type="info" effect="dark">出发</el-tag>
        <span class="chain-anchor__name">{{ startNode.siteName }} ({{ startNode.siteNo }})</span>
        <span class="chain-anchor__meta">0.0 km · 0.0 kg</span>
      </div>

      <!-- 配送停靠节点链 -->
      <div v-if="deliveryStops.length" class="route-card__stops">
        <div
          v-for="(stop, index) in deliveryStops"
          :key="`${stop.siteNo}-${index}`"
          class="stop-item"
        >
          <span class="stop-item__index" :style="{ background: color }">{{ index + 1 }}</span>
          <div class="stop-item__main">
            <div class="stop-item__headline">
              <span class="stop-item__name">{{ stop.siteName }}</span>
              <span class="stop-item__no">{{ stop.siteNo }}</span>
              <el-tag
                v-if="stop.priority > 1"
                :type="PRIORITY_TAG_MAP[stop.priority]?.type || 'warning'"
                size="small"
                effect="light"
              >
                {{ PRIORITY_TAG_MAP[stop.priority]?.text }}
              </el-tag>
            </div>
            <div class="stop-item__sub">
              <span>本段 {{ formatDistance(stop.legDistance) }}</span>
              <span>累计 {{ formatDistance(stop.cumulativeDistance) }}</span>
              <span>货重 {{ formatNumber(stop.weight, 1) }} kg（累计 {{ formatNumber(stop.cumulativeLoad, 1) }} kg）</span>
              <span>预计 {{ stop.arrivalTimeMin !== undefined ? formatClock(stop.arrivalTimeMin) : '-' }} 到达</span>
            </div>
          </div>

          <div class="stop-item__actions">
            <el-button
              link
              size="small"
              :icon="ArrowUp"
              title="前移一位"
              :disabled="adjusting || index === 0"
              @click="emitStopAction('MOVE_UP', stop.siteNo)"
            />
            <el-button
              link
              size="small"
              :icon="ArrowDown"
              title="后移一位"
              :disabled="adjusting || index === deliveryStops.length - 1"
              @click="emitStopAction('MOVE_DOWN', stop.siteNo)"
            />
            <el-button
              link
              size="small"
              type="danger"
              :icon="Delete"
              title="移除该停靠点"
              :disabled="adjusting"
              @click="emitStopAction('REMOVE', stop.siteNo)"
            />
          </div>
        </div>
      </div>
      <el-empty v-else description="当前车辆暂无配送停靠点，可通过「临时插单」添加" :image-size="52" />

      <!-- 返程中心 -->
      <div v-if="endNode && chainNodes.length > 1" class="chain-anchor chain-anchor--end">
        <el-tag size="small" type="info" effect="plain">返仓</el-tag>
        <span class="chain-anchor__name">{{ endNode.siteName }} ({{ endNode.siteNo }})</span>
        <span class="chain-anchor__meta">
          返程 {{ formatDistance(endNode.legDistance) }} · 累计 {{ formatDistance(endNode.cumulativeDistance) }} · 预计 {{ formatClock(endNode.arrivalTimeMin) }}
        </span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.route-card {
  border: 1px solid var(--app-border);
  border-top: 3px solid #2563eb;
  border-radius: 0px;
  padding: 14px 16px;
  background: #fff;
}
.route-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}
.route-card__title {
  display: flex;
  align-items: center;
  gap: 8px;
}
.route-card__header-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.route-card__dot {
  width: 10px;
  height: 10px;
  border-radius: 0px;
}
.route-card__metrics {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--app-text-tertiary);
}
.route-card__metrics strong {
  color: var(--app-text-primary);
  font-weight: 600;
}
.insert-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 10px;
  background: #f5f8ff;
  border: 1px solid #d6e4ff;
}
.route-card__full-path {
  margin-bottom: 10px;
  padding: 8px 10px;
  background: #f8fafc;
  border: 1px solid var(--app-border);
  font-size: 12px;
  line-height: 1.6;
}
.route-card__full-path-label {
  color: var(--app-text-tertiary);
  font-weight: 500;
}
.route-card__full-path-text {
  color: var(--app-text-primary);
}
.route-card__chain {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.chain-anchor {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 8px;
  background: #fafbfd;
  border-left: 2px solid #cbd5e1;
  font-size: 12px;
}
.chain-anchor__name {
  font-weight: 500;
  color: var(--app-text-primary);
}
.chain-anchor__meta {
  margin-left: auto;
  color: var(--app-text-tertiary);
  font-size: 11.5px;
}
.route-card__stops {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-left: 8px;
  border-left: 2px dashed #dbe3f0;
  margin-left: 8px;
}
.stop-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  border: 1px solid transparent;
  background: #fcfdff;
}
.stop-item:hover {
  background: #f7f9fd;
  border-color: var(--app-border);
}
.stop-item__index {
  width: 20px;
  height: 20px;
  flex: none;
  border-radius: 0px;
  color: #fff;
  font-size: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.stop-item__main {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
  flex: 1;
}
.stop-item__headline {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.stop-item__name {
  font-size: 13px;
  font-weight: 500;
  color: var(--app-text-primary);
}
.stop-item__no {
  font-size: 11px;
  color: var(--app-text-tertiary);
}
.stop-item__sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 11.5px;
  color: var(--app-text-secondary);
}
.stop-item__actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: none;
}
</style>
