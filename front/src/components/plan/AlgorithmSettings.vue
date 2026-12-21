<!--
  模块职责：调度策略、统一运力参数与运行环境设置（策略选择、单车最大载重、平均速度、时段/天气/周末、动态路况评估）。
-->
<script setup>
import { computed } from 'vue'
import {
  ALGORITHM_OPTIONS,
  WEATHER_OPTIONS,
} from '../../features/plan/constants.js'
import HelpTip from '../common/HelpTip.vue'

const algorithm = defineModel('algorithm', { type: String, required: true })
const gaGenerations = defineModel('gaGenerations', { type: Number, required: true })
const saIterations = defineModel('saIterations', { type: Number, required: true })
const maxCapacity = defineModel('maxCapacity', { type: Number, required: true })
const vehicleSpeed = defineModel('vehicleSpeed', { type: Number, required: true })
const environment = defineModel('environment', { type: Object, required: true })
const enablePrediction = defineModel('enablePrediction', { type: Boolean, required: true })

/** 时段下拉选项：0-23 点 */
const hourOptions = Array.from({ length: 24 }, (_, hour) => ({
  label: `${String(hour).padStart(2, '0')}:00`,
  value: hour,
}))

const strategyTooltip = computed(() =>
  ALGORITHM_OPTIONS.map((option) => `• ${option.label}：${option.hint}`).join('\n'),
)

const hasIterationParam = computed(() => algorithm.value === 'GA' || algorithm.value === 'SA')
const speedKmPerHour = computed(() => Math.round((Number(vehicleSpeed.value) || 0) * 60))

function updateEnvironment(patch) {
  environment.value = { ...environment.value, ...patch }
}
</script>

<template>
  <el-card shadow="never" class="panel-card">
    <template #header>
      <div class="card-header">
        <span class="card-header__title">
          ② 调度策略与运力环境
          <HelpTip
            content="配置路径优化策略、单车默认运力参数（最大载重与平均行驶速度）以及当前时段、天气、工作日特征。"
          />
        </span>
      </div>
    </template>

    <el-form label-position="top" class="algo-form">
      <el-form-item>
        <template #label>
          <span class="field-label">
            调度策略
            <HelpTip :content="strategyTooltip" :max-width="320" />
          </span>
        </template>
        <el-radio-group v-model="algorithm" class="algo-radio-group">
          <el-radio-button
            v-for="option in ALGORITHM_OPTIONS"
            :key="option.value"
            :value="option.value"
          >
            {{ option.label }}
          </el-radio-button>
        </el-radio-group>
      </el-form-item>

      <!-- 统一运力参数 -->
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item>
            <template #label>
              <span class="field-label">
                车辆最大载重 (kg)
                <HelpTip content="单车默认载重上限；规划时自动按该上限切分配送趟次，单点超重或临时插单超载将触发规则告警。" />
              </span>
            </template>
            <el-input-number
              v-model="maxCapacity"
              :min="10"
              :max="5000"
              :step="10"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item>
            <template #label>
              <span class="field-label">
                平均行驶速度 (km/min)
                <HelpTip :content="`当前约 ${speedKmPerHour} km/h，修改后将自动重新换算各路段的基准通行耗时。`" />
              </span>
            </template>
            <el-input-number
              v-model="vehicleSpeed"
              :min="0.1"
              :max="5"
              :step="0.1"
              :precision="2"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="12">
        <el-col v-if="algorithm === 'GA'" :span="8">
          <el-form-item>
            <template #label>
              <span class="field-label">
                迭代代数
                <HelpTip content="优化演化代数，数值越大搜索越充分，耗时也会相应增加。" />
              </span>
            </template>
            <el-input-number v-model="gaGenerations" :min="10" :max="200" :step="10" controls-position="right" style="width: 100%" />
          </el-form-item>
        </el-col>

        <el-col v-if="algorithm === 'SA'" :span="8">
          <el-form-item>
            <template #label>
              <span class="field-label">
                迭代步数
                <HelpTip content="搜索步数，控制邻域扰动与寻优的细致程度。" />
              </span>
            </template>
            <el-input-number v-model="saIterations" :min="20" :max="500" :step="20" controls-position="right" style="width: 100%" />
          </el-form-item>
        </el-col>

        <el-col :span="hasIterationParam ? 8 : 12">
          <el-form-item label="当前时段">
            <el-select
              :model-value="environment.hourOfDay"
              style="width: 100%"
              @update:model-value="updateEnvironment({ hourOfDay: $event })"
            >
              <el-option
                v-for="hour in hourOptions"
                :key="hour.value"
                :label="hour.label"
                :value="hour.value"
              />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="hasIterationParam ? 8 : 12">
          <el-form-item label="天气">
            <el-select
              :model-value="environment.weather"
              style="width: 100%"
              @update:model-value="updateEnvironment({ weather: $event })"
            >
              <el-option
                v-for="weather in WEATHER_OPTIONS"
                :key="weather.value"
                :label="weather.label"
                :value="weather.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="12" class="env-switch-row">
        <el-col :span="12">
          <el-form-item>
            <template #label>
              <span class="field-label">
                动态路况评估
                <HelpTip content="开启后将结合时段、天气与工作日条件评估通行状况，动态调整预计耗时与时间窗校验。" />
              </span>
            </template>
            <el-switch
              v-model="enablePrediction"
              active-text="已开启"
              inactive-text="已关闭"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="日期类型">
            <el-switch
              :model-value="environment.isWeekend"
              active-text="周末"
              inactive-text="工作日"
              @update:model-value="updateEnvironment({ isWeekend: $event })"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
  </el-card>
</template>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}
.card-header__title,
.field-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.algo-radio-group {
  display: flex;
  flex-wrap: wrap;
}
.env-switch-row :deep(.el-form-item) {
  margin-bottom: 0;
}
</style>
