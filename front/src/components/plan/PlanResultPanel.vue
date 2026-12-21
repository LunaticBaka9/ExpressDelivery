<!--
  模块职责：规划结果面板——KPI、路线图、收敛曲线、车辆路线与规则报告的装配展示。
  使用方式：
    <PlanResultPanel :result="result" :nodes="nodes" :loading="running" />
  说明：本组件是“结果展示组合层”，派生数据计算全部复用领域层纯函数，不内嵌算法逻辑。
-->
<script setup>
import { computed } from 'vue'
import StatCard from '../common/StatCard.vue'
import RouteMap from './RouteMap.vue'
import ConvergenceChart from './ConvergenceChart.vue'
import RouteCard from './RouteCard.vue'
import ViolationTable from './ViolationTable.vue'
import { summarizePlanResult } from '../../domain/plan/plan-summary.js'
import { buildRouteMapModel } from '../../domain/plan/route-geometry.js'
import { buildConvergenceSeries } from '../../domain/plan/convergence-series.js'
import {
  ALGORITHM_OPTIONS,
  VEHICLE_COLORS,
} from '../../features/plan/constants.js'
import { formatClock, formatDistance, formatNumber } from '../../utils/formatters.js'

const props = defineProps({
  /** 归一化后的规划结果 */
  result: { type: Object, default: null },
  /** 场景站点（用于路线图与站点名称解析） */
  nodes: { type: Array, default: () => [] },
  /** 无向路网边（用于在路线图底图绘制通车/封路道路） */
  edges: { type: Array, default: () => [] },
  /** 运行中状态 */
  loading: { type: Boolean, default: false },
  /** 动态调整路线中状态 */
  adjusting: { type: Boolean, default: false },
})

const emit = defineEmits(['adjust-route'])

const summary = computed(() => summarizePlanResult(props.result))

const algorithmLabel = computed(
  () => ALGORITHM_OPTIONS.find((option) => option.value === props.result?.algorithm)?.label
    ?? props.result?.algorithm
    ?? '',
)

const mapModel = computed(() => {
  if (!props.result) return null
  return buildRouteMapModel({
    nodes: props.nodes,
    edges: props.edges,
    routes: props.result.routes,
    width: 760,
    height: 380,
  })
})

const series = computed(() => {
  if (!props.result) return null
  return buildConvergenceSeries(props.result.convergenceHistory, { width: 680, height: 240 })
})
</script>

<template>
  <div class="page-stack">
    <el-skeleton v-if="loading" :rows="6" animated class="panel-card result-skeleton" />

    <template v-else-if="result">
      <el-alert
        :type="summary.feasible ? 'success' : 'error'"
        show-icon
        :closable="false"
        :title="
          summary.feasible
            ? `${algorithmLabel} 规划完成，方案可行`
            : `${algorithmLabel} 规划完成，但存在硬约束违规`
        "
        :description="`共 ${summary.routeCount} 条路线、${summary.stopCount} 个配送点，规则罚分 ${formatNumber(
          result.ruleReport.totalPenalty,
        )}。`"
      />

      <div class="stat-grid">
        <StatCard
          label="总配送里程"
          :value="formatDistance(summary.totalDistance)"
          hint="含返程路段"
          icon="Odometer"
          tone="blue"
        />
        <StatCard
          label="最晚返回时刻"
          :value="formatClock(summary.makespanMin)"
          hint="最晚返仓时间（含站点等待）"
          icon="Timer"
          tone="purple"
        />
        <StatCard
          label="配送点 / 路线"
          :value="`${summary.stopCount} / ${summary.routeCount}`"
          :hint="`有效总货重 ${formatNumber(summary.totalLoad, 1)} kg`"
          icon="Van"
          tone="green"
        />
        <StatCard
          label="路况通行系数"
          :value="formatNumber(summary.predictedTrafficFactor, 2)"
          hint="结合时段与天气评估的通行时间倍率"
          icon="TrendCharts"
          tone="orange"
        />
      </div>

      <el-row :gutter="16">
        <el-col :xs="24" :lg="15">
          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="card-header">
                <span>配送路线图</span>
                <span class="card-header__hint">按车辆着色，圆点为配送点</span>
              </div>
            </template>
            <RouteMap :map="mapModel" />
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="9">
          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="card-header">
                <span>方案优化趋势</span>
                <span class="card-header__hint">综合成本越低越优</span>
              </div>
            </template>
            <ConvergenceChart :series="series" />
          </el-card>
        </el-col>
      </el-row>

      <el-card shadow="never" class="panel-card">
        <template #header>
          <div class="card-header">
            <span>车辆配送路线</span>
            <span class="card-header__hint">支持单车临时插单、移除停靠点与顺序微调，实时重算里程与时限</span>
          </div>
        </template>
        <div class="route-grid">
          <RouteCard
            v-for="(route, index) in result.routes"
            :key="route.vehicleId"
            :route="route"
            :nodes="nodes"
            :color="VEHICLE_COLORS[index % VEHICLE_COLORS.length]"
            :adjusting="adjusting"
            @adjust="emit('adjust-route', $event)"
          />
        </div>
      </el-card>

      <el-card shadow="never" class="panel-card">
        <template #header>
          <div class="card-header">
            <span>配送规则校验</span>
            <el-tag :type="summary.feasible ? 'success' : 'danger'" size="small">
              {{ summary.feasible ? '可行' : '不可行' }}
            </el-tag>
          </div>
        </template>
        <ViolationTable :report="result.ruleReport" />
      </el-card>
    </template>

    <el-empty
      v-else
      description="尚未运行规划：请在「场景与参数」页签配置场景后点击「运行配送规划」"
    />
  </div>
</template>

<style scoped>
.result-skeleton {
  padding: 20px;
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
.route-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(420px, 1fr));
  gap: 14px;
}
@media (max-width: 720px) {
  .route-grid {
    grid-template-columns: 1fr;
  }
}
</style>
