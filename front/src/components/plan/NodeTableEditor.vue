<!--
  模块职责：配送站点编辑表（重量 / 需求量 / 优先级 / 时间窗 / 服务时长），UI 仅上抛修改事件。
  使用方式：
    <NodeTableEditor :nodes="nodes" @update-node="scenario.updateNode" />
  说明：
    - 配送中心行（CENTER）的重量、优先级不可编辑；
    - 每个单元格通过 update-node 事件回传 { siteNo, patch }，不直接改 props。
-->
<script setup>
import { PRIORITY_OPTIONS } from '../../features/shared/enums.js'
import { formatCoordinate } from '../../utils/formatters.js'

defineProps({
  /** 场景站点列表（含配送中心） */
  nodes: { type: Array, default: () => [] },
})

const emit = defineEmits(['update-node'])

const isCenter = (node) => node.siteType === 'CENTER'

/** 统一回传字段修改 */
function patchNode(node, patch) {
  emit('update-node', { siteNo: node.siteNo, patch })
}
</script>

<template>
  <el-table :data="nodes" size="small" style="width: 100%" max-height="380">
    <el-table-column label="站点" min-width="150" fixed>
      <template #default="{ row }">
        <div class="site-cell">
          <el-tag :type="isCenter(row) ? 'danger' : 'primary'" size="small" effect="light">
            {{ isCenter(row) ? '中心' : '配送点' }}
          </el-tag>
          <span class="site-cell__name">{{ row.siteName }}</span>
          <span class="site-cell__no">{{ row.siteNo }}</span>
        </div>
      </template>
    </el-table-column>

    <el-table-column label="坐标" width="110">
      <template #default="{ row }">
        <span class="mono">{{ formatCoordinate(row.coordX, row.coordY) }}</span>
      </template>
    </el-table-column>

    <el-table-column label="重量(kg)" width="130">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.weight"
          :min="0"
          :step="5"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { weight: $event })"
        />
      </template>
    </el-table-column>

    <el-table-column label="需求量(件)" width="130">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.demand"
          :min="0"
          :step="1"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { demand: $event })"
        />
      </template>
    </el-table-column>

    <el-table-column label="优先级" width="110">
      <template #default="{ row }">
        <el-select
          :model-value="row.priority"
          size="small"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { priority: $event })"
        >
          <el-option
            v-for="option in PRIORITY_OPTIONS"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
      </template>
    </el-table-column>

    <el-table-column label="最早到达(min)" width="130">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.earliestMinute"
          :min="0"
          :max="1440"
          :step="30"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { earliestMinute: $event })"
        />
      </template>
    </el-table-column>

    <el-table-column label="最晚到达(min)" width="130">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.latestMinute"
          :min="0"
          :max="1440"
          :step="30"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { latestMinute: $event })"
        />
      </template>
    </el-table-column>

    <el-table-column label="服务时长(min)" width="130">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.serviceMin"
          :min="0"
          :step="5"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { serviceMin: $event })"
        />
      </template>
    </el-table-column>

    <template #empty>
      <el-empty description="暂无站点，请选择中心与商家或加载示例场景" :image-size="80" />
    </template>
  </el-table>
</template>

<style scoped>
.site-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.site-cell__name {
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.site-cell__no {
  font-size: 11px;
  color: var(--app-text-tertiary);
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
</style>
