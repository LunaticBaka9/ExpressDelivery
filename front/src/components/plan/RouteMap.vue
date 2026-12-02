<!--
  模块职责：SVG 配送路线图渲染——按车辆绘制折线、站点与图例，纯展示组件。
  使用方式：
    <RouteMap :map="mapModel" />
  数据来源：domain/plan/route-geometry.js 的 buildRouteMapModel（已计算好投影坐标与 path）。
  说明：组件只负责配色与绘制；坐标投影、路线聚合均在领域层完成。
-->
<script setup>
import { computed, useId } from 'vue'
import { VEHICLE_COLORS } from '../../features/plan/constants.js'

const props = defineProps({
  /** 路线图模型 { width, height, sites, polylines } */
  map: { type: Object, default: null },
})

const patternId = `route-grid-${useId()}`

/** 给每条路线分配配色（按车辆顺序循环取色） */
const polylines = computed(() =>
  (props.map?.polylines ?? []).map((line, index) => ({
    ...line,
    color: VEHICLE_COLORS[index % VEHICLE_COLORS.length],
  })),
)
</script>

<template>
  <div class="route-map">
    <template v-if="map && map.sites.length">
      <svg
        :viewBox="`0 0 ${map.width} ${map.height}`"
        class="route-map__svg"
        role="img"
        aria-label="配送路线图"
      >
        <defs>
          <pattern :id="patternId" width="40" height="40" patternUnits="userSpaceOnUse">
            <path d="M 40 0 L 0 0 0 40" fill="none" stroke="#eef1f6" stroke-width="1" />
          </pattern>
        </defs>

        <rect :width="map.width" :height="map.height" :fill="`url(#${patternId})`" rx="10" />

        <!-- 路线折线 -->
        <g>
          <path
            v-for="line in polylines"
            :key="line.vehicleId"
            :d="line.path"
            fill="none"
            :stroke="line.color"
            stroke-width="2.4"
            stroke-linejoin="round"
            stroke-linecap="round"
            opacity="0.9"
          />
        </g>

        <!-- 站点 -->
        <g v-for="site in map.sites" :key="site.siteNo">
          <circle
            v-if="site.isCenter"
            :cx="site.x"
            :cy="site.y"
            r="9"
            fill="#1f2937"
            stroke="#ffffff"
            stroke-width="3"
          />
          <circle
            v-else
            :cx="site.x"
            :cy="site.y"
            r="5.5"
            fill="#ffffff"
            stroke="#2563eb"
            stroke-width="2.4"
          />
          <text :x="site.x + 10" :y="site.y - 8" class="route-map__label">
            {{ site.siteName }}
          </text>
        </g>
      </svg>

      <div class="route-map__legend">
        <span v-for="line in polylines" :key="line.vehicleId" class="route-map__legend-item">
          <i :style="{ background: line.color }"></i>{{ line.vehicleId }}
        </span>
        <span class="route-map__legend-item">
          <i class="route-map__center-dot"></i>配送中心
        </span>
      </div>
    </template>

    <el-empty v-else description="暂无可绘制的站点坐标" :image-size="80" />
  </div>
</template>

<style scoped>
.route-map {
  width: 100%;
}
.route-map__svg {
  display: block;
  width: 100%;
  height: auto;
  border-radius: 12px;
  background: #fbfcfe;
  border: 1px solid var(--app-border);
}
.route-map__label {
  font-size: 10px;
  fill: #475467;
  pointer-events: none;
}
.route-map__legend {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--app-text-secondary);
}
.route-map__legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.route-map__legend-item i {
  width: 14px;
  height: 4px;
  border-radius: 2px;
  display: inline-block;
}
.route-map__center-dot {
  width: 10px !important;
  height: 10px !important;
  border-radius: 50% !important;
  background: #1f2937;
}
</style>
