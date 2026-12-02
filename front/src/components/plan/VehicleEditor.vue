<!--
  模块职责：配送车队编辑（车辆编号、最大载重、平均速度、增删车辆）。
  使用方式：
    <VehicleEditor :vehicles="vehicles" @update-vehicle="..." @add="..." @remove="..." />
  说明：车辆数据参与载重约束与路线切分；组件只负责展示与事件，不修改数组本身。
-->
<script setup>
import { Delete, Plus } from '@element-plus/icons-vue'
import { MAX_VEHICLES } from '../../features/plan/constants.js'

defineProps({
  /** 车辆列表 [{ vehicleId, maxLoad, speedKmPerMin }] */
  vehicles: { type: Array, default: () => [] },
})

const emit = defineEmits(['update-vehicle', 'add', 'remove'])

function patchVehicle(index, patch) {
  emit('update-vehicle', { index, patch })
}
</script>

<template>
  <div class="vehicle-editor">
    <el-table :data="vehicles" size="small" style="width: 100%">
      <el-table-column label="车辆" width="90">
        <template #default="{ row }">
          <el-tag type="primary" effect="light" size="small">{{ row.vehicleId }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="最大载重(kg)" min-width="150">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.maxLoad"
            :min="1"
            :max="5000"
            :step="10"
            size="small"
            controls-position="right"
            style="width: 100%"
            @update:model-value="patchVehicle($index, { maxLoad: $event })"
          />
        </template>
      </el-table-column>
      <el-table-column label="平均速度(km/min)" min-width="150">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.speedKmPerMin"
            :min="0.05"
            :max="5"
            :step="0.05"
            :precision="2"
            size="small"
            controls-position="right"
            style="width: 100%"
            @update:model-value="patchVehicle($index, { speedKmPerMin: $event })"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="80" align="center">
        <template #default="{ $index }">
          <el-button
            link
            type="danger"
            :icon="Delete"
            :disabled="vehicles.length <= 1"
            @click="emit('remove', $index)"
          />
        </template>
      </el-table-column>
    </el-table>

    <div class="vehicle-editor__footer">
      <el-button
        :icon="Plus"
        size="small"
        :disabled="vehicles.length >= MAX_VEHICLES"
        @click="emit('add')"
      >
        新增车辆（{{ vehicles.length }}/{{ MAX_VEHICLES }}）
      </el-button>
      <span class="hint">车辆按载重依次切分配送任务，载重不足会产生硬约束违规。</span>
    </div>
  </div>
</template>

<style scoped>
.vehicle-editor__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  flex-wrap: wrap;
}
.hint {
  font-size: 12px;
  color: var(--app-text-tertiary);
}
</style>
