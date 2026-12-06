<!--
  模块职责：SVG 路网与配送路线图渲染——展示底层无向道路（通车/封路）、车辆规划路线与最短路径高亮。
-->
<script setup>
import { computed, useId } from 'vue'
import { VEHICLE_COLORS } from '../../features/plan/constants.js'

const props = defineProps({
  /** 路线图模型 { width, height, roadLines, sites, polylines, highlightPolyline } */
  map: { type: Object, default: null },
})

const patternId = `route-grid-${useId()}`

const polylines = computed(() =>
  (props.map?.polylines ?? []).map((line, index) => ({
    ...line,
    color: VEHICLE_COLORS[index % VEHICLE_COLORS.length],
  })),
)

const hasClosedRoads = computed(() => (props.map?.roadLines ?? []).some((road) => road.status === 0))
</script>

<template>
  <div class="route-map">
    <template v-if="map && map.sites.length">
      <svg
        :viewBox="`0 0 ${map.width} ${map.height}`"
        class="route-map__svg"
        role="img"
        aria-label="无向路网与配送路线图"
      >
        <defs>
          <pattern :id="patternId" width="40" height="40" patternUnits="userSpaceOnUse">
            <path d="M 40 0 L 0 0 0 40" fill="none" stroke="#eef1f6" stroke-width="1" />
          </pattern>
        </defs>

        <rect :width="map.width" :height="map.height" :fill="`url(#${patternId})`" rx="10" />

        <!-- 底层纯双向无向道路网络 -->
        <g>
          <template v-for="road in map.roadLines" :key="`${road.fromNo}-${road.toNo}`">
            <line
              :x1="road.x1"
              :y1="road.y1"
              :x2="road.x2"
              :y2="road.y2"
              :stroke="road.status === 0 ? '#ef4444' : '#cbd5e1'"
              :stroke-width="road.status === 0 ? 1.8 : 1.6"
              :stroke-dasharray="road.status === 0 ? '5 4' : undefined"
              opacity="0.9"
            />
            <text :x="road.mx" :y="road.my - 4" text-anchor="middle" class="route-map__edge-label">
              {{ road.status === 0 ? '封路' : `${road.distance.toFixed(1)}` }}
            </text>
          </template>
        </g>

        <!-- 车辆规划路线折线（沿无向路网展开的完整路径） -->
        <g>
          <path
            v-for="line in polylines"
            :key="line.vehicleId"
            :d="line.path"
            fill="none"
            :stroke="line.color"
            stroke-width="3"
            stroke-linejoin="round"
            stroke-linecap="round"
            opacity="0.92"
          />
        </g>

        <!-- 最短路径搜索高亮折线 -->
        <path
          v-if="map.highlightPolyline"
          :d="map.highlightPolyline.path"
          fill="none"
          stroke="#2563eb"
          stroke-width="3.4"
          stroke-linejoin="round"
          stroke-linecap="round"
        />

        <!-- 站点顶点 -->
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
            v-else-if="site.isStart || site.isEnd"
            :cx="site.x"
            :cy="site.y"
            r="7.5"
            :fill="site.isStart ? '#16a34a' : '#dc2626'"
            stroke="#ffffff"
            stroke-width="2.4"
          />
          <circle
            v-else-if="site.isTransit"
            :cx="site.x"
            :cy="site.y"
            r="6.5"
            fill="#f59e0b"
            stroke="#ffffff"
            stroke-width="2.4"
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
            {{ site.siteName }} ({{ site.siteNo }})
          </text>
        </g>
      </svg>

      <div class="route-map__legend">
        <span class="route-map__legend-item">
          <i class="route-map__road-open"></i>双向通车道路
        </span>
        <span v-if="hasClosedRoads" class="route-map__legend-item">
          <i class="route-map__road-closed"></i>封路不可通行
        </span>
        <span v-for="line in polylines" :key="line.vehicleId" class="route-map__legend-item">
          <i :style="{ background: line.color }"></i>{{ line.vehicleId }}
        </span>
        <span v-if="map.highlightPolyline" class="route-map__legend-item">
          <i style="background: #2563eb"></i>最短路径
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
  border-radius: 0px;
  background: #fbfcfe;
  border: 1px solid var(--app-border);
}
.route-map__label {
  font-size: 10px;
  fill: #344054;
  pointer-events: none;
}
.route-map__edge-label {
  font-size: 9px;
  fill: #94a3b8;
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
  border-radius: 0px;
  display: inline-block;
}
.route-map__road-open {
  background: #cbd5e1;
  height: 2px !important;
}
.route-map__road-closed {
  background: repeating-linear-gradient(90deg, #ef4444 0 4px, transparent 4px 8px);
  height: 2px !important;
}
.route-map__center-dot {
  width: 10px !important;
  height: 10px !important;
  border-radius: 0px !important;
  background: #1f2937;
}
</style>
