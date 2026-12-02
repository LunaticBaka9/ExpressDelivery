<!--
  模块职责：规则引擎校验报告展示——可行性结论、违规明细与罚分。
  使用方式：
    <ViolationTable :report="result.ruleReport" />
  说明：规则判定完全由后端算法服务产生，前端只负责呈现；无违规时展示通过提示。
-->
<script setup>
import { computed } from 'vue'
import { RULE_SEVERITY_TAG } from '../../features/plan/constants.js'
import { formatNumber } from '../../utils/formatters.js'

const props = defineProps({
  /** 规则报告 { feasible, totalPenalty, summary, violations } */
  report: { type: Object, default: null },
})

const violations = computed(() => props.report?.violations ?? [])
const feasible = computed(() => props.report?.feasible !== false)
</script>

<template>
  <div class="violation-table">
    <el-alert
      v-if="feasible && violations.length === 0"
      type="success"
      show-icon
      :closable="false"
      title="规则校验通过"
      :description="report?.summary || '载重、时间窗与优先级约束均满足。'"
    />
    <el-alert
      v-else
      :type="feasible ? 'warning' : 'error'"
      show-icon
      :closable="false"
      :title="feasible ? '方案可行，但存在软约束告警' : '存在硬约束违规，方案不可行'"
      :description="`${report?.summary || ''} 总罚分 ${formatNumber(report?.totalPenalty ?? 0)}`"
    />

    <el-table v-if="violations.length" :data="violations" size="small" class="violation-table__table">
      <el-table-column label="等级" width="100">
        <template #default="{ row }">
          <el-tag :type="RULE_SEVERITY_TAG[row.severity]?.type || 'info'" size="small" effect="light">
            {{ RULE_SEVERITY_TAG[row.severity]?.text || row.severity }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="ruleName" label="规则" width="160" />
      <el-table-column label="车辆" width="90">
        <template #default="{ row }">{{ row.vehicleId || '-' }}</template>
      </el-table-column>
      <el-table-column label="站点" width="90">
        <template #default="{ row }">{{ row.siteNo || '-' }}</template>
      </el-table-column>
      <el-table-column prop="message" label="说明" min-width="320" show-overflow-tooltip />
      <el-table-column label="罚分" width="90" align="right">
        <template #default="{ row }">{{ formatNumber(row.penalty) }}</template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.violation-table__table {
  margin-top: 12px;
}
</style>
