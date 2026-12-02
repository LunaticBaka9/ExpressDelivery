<!--
  模块职责：规划算法与运行环境设置（算法选择、GA/SA 参数、时段/天气/周末、预测开关）。
  使用方式：
    <AlgorithmSettings
      v-model:algorithm="algorithm"
      v-model:gaGenerations="gaGenerations"
      v-model:saIterations="saIterations"
      v-model:environment="environment"
      v-model:enablePrediction="enablePrediction"
    />
  说明：选项数据来自 features/plan/constants.js；本组件不运行算法、不发请求。
-->
<script setup>
import { computed } from 'vue'
import {
  ALGORITHM_OPTIONS,
  WEATHER_OPTIONS,
} from '../../features/plan/constants.js'

const algorithm = defineModel('algorithm', { type: String, required: true })
const gaGenerations = defineModel('gaGenerations', { type: Number, required: true })
const saIterations = defineModel('saIterations', { type: Number, required: true })
const environment = defineModel('environment', { type: Object, required: true })
const enablePrediction = defineModel('enablePrediction', { type: Boolean, required: true })

/** 时段下拉选项：0-23 点 */
const hourOptions = Array.from({ length: 24 }, (_, hour) => ({
  label: `${String(hour).padStart(2, '0')}:00`,
  value: hour,
}))

const algorithmHint = computed(
  () => ALGORITHM_OPTIONS.find((option) => option.value === algorithm.value)?.hint ?? '',
)

/** 统一更新环境对象（保持不可变更新，触发 v-model 事件） */
function updateEnvironment(patch) {
  environment.value = { ...environment.value, ...patch }
}
</script>

<template>
  <el-card shadow="never" class="panel-card">
    <template #header>
      <div class="card-header">
        <span>② 优化算法与运行环境</span>
      </div>
    </template>

    <el-form label-position="top">
      <el-form-item label="优化算法">
        <el-radio-group v-model="algorithm">
          <el-radio-button
            v-for="option in ALGORITHM_OPTIONS"
            :key="option.value"
            :value="option.value"
          >
            {{ option.label }}
          </el-radio-button>
        </el-radio-group>
        <p class="field-hint">{{ algorithmHint }}</p>
      </el-form-item>

      <el-form-item v-if="algorithm === 'GA'" label="迭代代数（generations）">
        <el-input-number v-model="gaGenerations" :min="10" :max="200" :step="10" style="width: 100%" />
      </el-form-item>

      <el-form-item v-if="algorithm === 'SA'" label="退火迭代次数（iterations）">
        <el-input-number v-model="saIterations" :min="20" :max="500" :step="20" style="width: 100%" />
      </el-form-item>

      <el-divider content-position="left">运行环境</el-divider>

      <el-row :gutter="12">
        <el-col :span="12">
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
        <el-col :span="12">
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

      <el-form-item label="拥堵预测（随机森林）">
        <div class="switch-row">
          <el-switch v-model="enablePrediction" />
          <span class="field-hint">
            开启后将根据时段、天气与周末预测通行时间系数，动态修正路权。
          </span>
        </div>
      </el-form-item>

      <el-form-item label="是否周末">
        <el-switch
          :model-value="environment.isWeekend"
          active-text="周末"
          inactive-text="工作日"
          @update:model-value="updateEnvironment({ isWeekend: $event })"
        />
      </el-form-item>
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
.field-hint {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--app-text-tertiary);
}
.switch-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.switch-row .field-hint {
  margin: 0;
}
.el-divider {
  margin: 4px 0 16px;
}
</style>
