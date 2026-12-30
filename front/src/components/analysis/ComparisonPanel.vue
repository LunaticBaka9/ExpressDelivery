<script setup>
import HistoryPlot from './HistoryPlot.vue'
import { computed } from 'vue'
const props = defineProps({ rows: Array })
const series = computed(() =>
  props.rows.slice(1).map((r) => ({ name: r.algorithm + ' 历史最优', values: r.history })),
)
const metrics = { cost: '综合代价', ms: '求解耗时（ms）' }
const improvement = (r) =>
  props.rows[0].cost ? ((1 - r.cost / props.rows[0].cost) * 100).toFixed(2) + '%' : '—'
</script>
<template>
  <table>
    <thead>
      <tr>
        <th>算法</th>
        <th>距离 km</th>
        <th>配送时间 min</th>
        <th>惩罚</th>
        <th>综合代价</th>
        <th>求解耗时 ms</th>
        <th>较 Greedy 改善</th>
      </tr>
    </thead>
    <tbody>
      <tr v-for="r in rows" :key="r.algorithm">
        <td>{{ r.algorithm }}</td>
        <td v-for="k in ['distance', 'minutes', 'penalty', 'cost', 'ms']" :key="k">
          {{ r[k].toFixed(k === 'ms' ? 3 : 2) }}
        </td>
        <td>{{ improvement(r) }}</td>
      </tr>
    </tbody>
  </table>
  <div class="charts">
    <div v-for="(name, key) in metrics" :key="key">
      <strong>{{ name }}</strong>
      <div v-for="r in rows" :key="r.algorithm" class="bars">
        {{ r.algorithm }}
        <i :style="{ width: (100 * r[key]) / (Math.max(...rows.map((x) => x[key])) || 1) + '%' }"></i
        >{{ r[key].toFixed(3) }}
      </div>
    </div>
    <HistoryPlot :series="series" unit="代 / 次" />
  </div>
  <small
    >综合代价 = 距离 + 0.2 × 配送时间 + 惩罚。单次求解计时，关闭追踪，共用路网矩阵。GA 每代评价 24 个个体，SA
    每次评价一个候选，横轴不代表等量计算。</small
  >
  <p v-for="r in rows" :key="r.algorithm">
    <strong>{{ r.algorithm }}</strong
    >　{{ r.paths.map((p) => p.join(' → ')).join('　/　') }}
  </p>
</template>
<style scoped>
.charts {
  display: grid;
  grid-template-columns: 1fr 1fr 1.6fr;
  gap: 28px;
  margin: 26px 0;
}
.bars {
  display: grid;
  grid-template-columns: 65px 1fr 64px;
  align-items: center;
  gap: 8px;
  margin: 14px 0;
  font-size: 13px;
}
i {
  background: #2579d3;
  height: 13px;
  min-width: 1px;
}
.bars:nth-child(3) i {
  background: #0a9876;
}
.bars:nth-child(4) i {
  background: #de8d26;
}
p {
  font-size: 13px;
  line-height: 1.6;
}
@media (max-width: 1150px) {
  .charts {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
