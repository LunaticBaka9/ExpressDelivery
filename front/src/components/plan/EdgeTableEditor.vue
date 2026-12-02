<!--
  模块职责：模拟路网边编辑（起终点、距离、双向、预估通行时间），支持重新生成全连接路网。
  使用方式：
    <EdgeTableEditor :edges="edges" @update-edge="..." @regenerate="..." />
  说明：路段由站点坐标自动生成，一般无需手工维护；组件只负责展示与事件上抛。
-->
<script setup>
import { Refresh } from '@element-plus/icons-vue'
import { formatDuration } from '../../utils/formatters.js'

defineProps({
  /** 路段列表 [{ fromNo, toNo, distance, baseTimeMin, bidirectional }] */
  edges: { type: Array, default: () => [] },
})

const emit = defineEmits(['update-edge', 'regenerate'])

function patchEdge(index, patch) {
  emit('update-edge', { index, patch })
}
</script>

<template>
  <div class="edge-editor">
    <div class="edge-editor__summary">
      <span>共 {{ edges.length }} 条路段</span>
      <el-button link type="primary" :icon="Refresh" @click="emit('regenerate')">
        按坐标重新生成
      </el-button>
    </div>

    <el-table :data="edges" size="small" max-height="300" style="width: 100%">
      <el-table-column label="起点" width="90">
        <template #default="{ row }">{{ row.fromNo }}</template>
      </el-table-column>
      <el-table-column label="终点" width="90">
        <template #default="{ row }">{{ row.toNo }}</template>
      </el-table-column>
      <el-table-column label="距离(km)" min-width="130">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.distance"
            :min="0.01"
            :step="0.5"
            :precision="2"
            size="small"
            controls-position="right"
            style="width: 100%"
            @update:model-value="patchEdge($index, { distance: $event })"
          />
        </template>
      </el-table-column>
      <el-table-column label="双向" width="70" align="center">
        <template #default="{ row, $index }">
          <el-switch
            :model-value="row.bidirectional"
            size="small"
            @update:model-value="patchEdge($index, { bidirectional: $event })"
          />
        </template>
      </el-table-column>
      <el-table-column label="预估通行" width="110">
        <template #default="{ row }">
          {{ row.baseTimeMin ? formatDuration(row.baseTimeMin) : '-' }}
        </template>
      </el-table-column>
    </el-table>

    <p class="edge-editor__hint">
      默认按站点坐标生成全连接无向图，通行时间由车辆平均速度换算；调整距离后会按新距离重新参与规划。
    </p>
  </div>
</template>

<style scoped>
.edge-editor__summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--app-text-secondary);
  margin-bottom: 8px;
}
.edge-editor__hint {
  margin: 10px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--app-text-tertiary);
}
</style>
