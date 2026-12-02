<!--
  模块职责：单车配送路线卡片——展示停靠顺序、到达时间、优先级、载重与里程。
  使用方式：
    <RouteCard v-for="(route, i) in result.routes" :key="route.vehicleId"
               :route="route" :nodes="nodes" :color="VEHICLE_COLORS[i % VEHICLE_COLORS.length]" />
  说明：只做展示，停靠点顺序与到达时间均来自算法结果，不在前端重算。
-->
<script setup>
import { computed } from 'vue'
import { PRIORITY_TAG_MAP } from '../../features/shared/enums.js'
import { formatClock, formatDistance, formatNumber } from '../../utils/formatters.js'

const props = defineProps({
  /** 单车路线 { vehicleId, stopSequence, fullPath, totalLoad, totalDistance, totalTimeMin, arrivalTimes } */
  route: { type: Object, required: true },
  /** 场景站点列表，用于解析站点名称与优先级 */
  nodes: { type: Array, default: () => [] },
  /** 路线主题色 */
  color: { type: String, default: '#2563eb' },
})

const nodeMap = computed(() => new Map(props.nodes.map((node) => [node.siteNo, node])))

/** 去掉首尾配送中心，得到实际配送点序列 */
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
</script>

<template>
  <div class="route-card" :style="{ borderTopColor: color }">
    <div class="route-card__header">
      <div class="route-card__title">
        <span class="route-card__dot" :style="{ background: color }"></span>
        <strong>{{ route.vehicleId }}</strong>
        <el-tag size="small" effect="plain">{{ stops.length }} 个配送点</el-tag>
      </div>
      <div class="route-card__metrics">
        <span>载重 <strong>{{ formatNumber(route.totalLoad, 1) }}</strong> kg</span>
        <span>里程 <strong>{{ formatDistance(route.totalDistance) }}</strong></span>
        <span>返回 <strong>{{ formatClock(route.totalTimeMin) }}</strong></span>
      </div>
    </div>

    <div v-if="stops.length" class="route-card__stops">
      <div v-for="(stop, index) in stops" :key="stop.siteNo" class="stop-item">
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
  border-radius: 12px;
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
  border-radius: 50%;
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
  border-radius: 8px;
}
.stop-item:hover {
  background: #f7f9fd;
}
.stop-item__index {
  width: 20px;
  height: 20px;
  flex: none;
  border-radius: 50%;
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
