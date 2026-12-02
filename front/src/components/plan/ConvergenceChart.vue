<!--
  模块职责：SVG 收敛曲线图——展示 GA/SA 每代最优代价变化，纯展示组件。
  使用方式：
    <ConvergenceChart :series="series" />
  数据来源：domain/plan/convergence-series.js 的 buildConvergenceSeries（已计算好坐标与刻度）。
  说明：无图表库依赖，避免引入重型可视化依赖；曲线几何由领域层纯函数生成。
-->
<script setup>
import { useId } from 'vue'
import { formatNumber } from '../../utils/formatters.js'

defineProps({
  /** 收敛序列模型 { width, height, path, areaPath, yTicks, first, last, generations, axis } */
  series: { type: Object, default: null },
})

const gradientId = `convergence-area-${useId()}`
</script>

<template>
  <div class="convergence">
    <template v-if="series">
      <svg
        :viewBox="`0 0 ${series.width} ${series.height}`"
        class="convergence__svg"
        role="img"
        aria-label="算法收敛曲线"
      >
        <defs>
          <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#2563eb" stop-opacity="0.22" />
            <stop offset="100%" stop-color="#2563eb" stop-opacity="0.02" />
          </linearGradient>
        </defs>

        <!-- 横向网格线与代价刻度 -->
        <g v-for="tick in series.yTicks" :key="tick.label">
          <line
            :x1="series.axis.left"
            :x2="series.axis.right"
            :y1="tick.y"
            :y2="tick.y"
            stroke="#eef1f6"
            stroke-dasharray="4 4"
          />
          <text :x="series.axis.left - 8" :y="tick.y + 4" text-anchor="end" class="convergence__tick">
            {{ tick.label }}
          </text>
        </g>

        <!-- 面积与曲线 -->
        <path :d="series.areaPath" :fill="`url(#${gradientId})`" />
        <path
          :d="series.path"
          fill="none"
          stroke="#2563eb"
          stroke-width="2.2"
          stroke-linejoin="round"
          stroke-linecap="round"
        />

        <!-- 最优点 -->
        <circle
          :cx="series.points[series.points.length - 1].x"
          :cy="series.points[series.points.length - 1].y"
          r="4"
          fill="#2563eb"
          stroke="#ffffff"
          stroke-width="2"
        />

        <!-- 横轴标注 -->
        <text :x="series.axis.left" :y="series.height - 8" class="convergence__axis">第 1 代</text>
        <text
          :x="series.axis.right"
          :y="series.height - 8"
          text-anchor="end"
          class="convergence__axis"
        >
          第 {{ series.generations }} 代
        </text>
      </svg>

      <div class="convergence__meta">
        <span>初始代价 <strong>{{ formatNumber(series.first) }}</strong></span>
        <el-icon color="#2563eb"><Right /></el-icon>
        <span>最终代价 <strong>{{ formatNumber(series.last) }}</strong></span>
      </div>
    </template>

    <el-empty v-else description="该算法未返回收敛历史" :image-size="80" />
  </div>
</template>

<style scoped>
.convergence {
  width: 100%;
}
.convergence__svg {
  display: block;
  width: 100%;
  height: auto;
}
.convergence__tick,
.convergence__axis {
  font-size: 10px;
  fill: #98a2b3;
}
.convergence__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 12.5px;
  color: var(--app-text-secondary);
}
.convergence__meta strong {
  color: var(--app-text-primary);
}
</style>
