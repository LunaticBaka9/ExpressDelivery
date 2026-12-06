<!--
  模块职责：单车配送路线卡片——展示配送停靠顺序与沿无向路网展开的完整通行路径（含中转节点）。
-->
<script setup>
import { computed } from 'vue'
import { PRIORITY_TAG_MAP } from '../../features/shared/enums.js'
import { formatClock, formatDistance, formatNumber } from '../../utils/formatters.js'

const props = defineProps({
  route: { type: Object, required: true },
  nodes: { type: Array, default: () => [] },
  color: { type: String, default: '#2563eb' },
})

const nodeMap = computed(() => new Map(props.nodes.map((node) => [node.siteNo, node])))

const stops = computed(() => {
  const sequence = props.route.stopSequence ?? []
  return sequence.slice(1, Math.max(1, sequence.length - 1)).map((siteNo) => {
    const node = nodeMap.value.get(siteNo)
    return {
      siteNo,
      siteName: node?.siteName ?? siteNo,
      priority: node?.priority ?? 1,
      arrival: props.route.arrivalTimes?.[siteNo],
    }
  })
})

const fullPathLabel = computed(() => {
  const full = props.route.fullPath ?? []
  if (!full.length) return ''
  return full.map((siteNo) => `${nodeMap.value.get(siteNo)?.siteName ?? siteNo}(${siteNo})`).join(' → ')
})

const hasTransit = computed(
  () => (props.route.fullPath?.length ?? 0) > (props.route.stopSequence?.length ?? 0),
)
</script>

<template>
  <div class="route-card" :style="{ borderTopColor: color }">
    <div class="route-card__header">
      <div class="route-card__title">
        <span class="route-card__dot" :style="{ background: color }"></span>
        <strong>{{ route.vehicleId }}</strong>
        <el-tag size="small" effect="plain">{{ stops.length }} 个配送点</el-tag>
        <el-tag v-if="hasTransit" size="small" type="warning" effect="light">含路网中转</el-tag>
      </div>
      <div class="route-card__metrics">
        <span>载重 <strong>{{ formatNumber(route.totalLoad, 1) }}</strong> kg</span>
        <span>里程 <strong>{{ formatDistance(route.totalDistance) }}</strong></span>
        <span>返回 <strong>{{ formatClock(route.totalTimeMin) }}</strong></span>
      </div>
    </div>

    <div v-if="fullPathLabel" class="route-card__full-path">
      <span class="route-card__full-path-label">无向图完整通行路径：</span>
      <span class="route-card__full-path-text">{{ fullPathLabel }}</span>
    </div>

    <div v-if="stops.length" class="route-card__stops">
      <div v-for="(stop, index) in stops" :key="`${stop.siteNo}-${index}`" class="stop-item">
        <span class="stop-item__index" :style="{ background: color }">{{ index + 1 }}</span>
        <div class="stop-item__main">
          <span class="stop-item__name">{{ stop.siteName }}</span>
          <span class="stop-item__no">{{ stop.siteNo }}</span>
        </div>
        <el-tag
          v-if="stop.priority > 1"
          :type="PRIORITY_TAG_MAP[stop.priority]?.type || 'warning'"
          size="small"
          effect="light"
        >
          {{ PRIORITY_TAG_MAP[stop.priority]?.text }}
        </el-tag>
        <el-tag size="small" type="info" effect="plain">
          预计 {{ stop.arrival !== undefined ? formatClock(stop.arrival) : '-' }} 到达
        </el-tag>
      </div>
    </div>
    <el-empty v-else description="该车辆未被分配配送点" :image-size="60" />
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
.route-card__stops {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.stop-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 8px;
  border-radius: 0px;
}
.stop-item:hover {
  background: #f7f9fd;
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
  min-width: 0;
  flex: 1;
}
.stop-item__name {
  font-size: 13px;
  color: var(--app-text-primary);
}
.stop-item__no {
  font-size: 11px;
  color: var(--app-text-tertiary);
}
</style>
