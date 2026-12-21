<!--
  模块职责：配送站点编辑表（重量 / 需求量 / 优先级 / HH:mm 时间窗 / 服务时长），UI 仅上抛修改事件。
  使用方式：
    <NodeTableEditor :nodes="nodes" @update-node="scenario.updateNode" />
  说明：
    - 配送中心行（CENTER）的重量、优先级与时间窗不可编辑；
    - 最早/最晚到达以 HH:mm 直观选择与展示，内部自动换算为当日分钟数（0..1440）传参；
    - 每个单元格通过 update-node 事件回传 { siteNo, patch }，不直接改 props。
-->
<script setup>
import { PRIORITY_OPTIONS } from '../../features/shared/enums.js'
import { formatCoordinate } from '../../utils/formatters.js'
import { formatWindowClock, parseWindowClock } from '../../utils/time.js'
import HelpTip from '../common/HelpTip.vue'

defineProps({
  /** 场景站点列表（含配送中心） */
  nodes: { type: Array, default: () => [] },
})

const emit = defineEmits(['update-node'])

const isCenter = (node) => node.siteType === 'CENTER'
const isInvalidWindow = (node) =>
  !isCenter(node) && Number(node.earliestMinute) > Number(node.latestMinute)

/** 统一回传字段修改 */
function patchNode(node, patch) {
  emit('update-node', { siteNo: node.siteNo, patch })
}

/** 将 HH:mm 换算为当日分钟数后回传 */
function handleWindowChange(node, field, clockText) {
  const minutes = parseWindowClock(clockText)
  if (minutes === null) return
  patchNode(node, { [field]: minutes })
}
</script>

<template>
  <el-table :data="nodes" size="small" style="width: 100%" max-height="380">
    <el-table-column label="站点" min-width="155" fixed>
      <template #default="{ row }">
        <div class="site-cell">
          <el-tag :type="isCenter(row) ? 'danger' : 'primary'" size="small" effect="light">
            {{ isCenter(row) ? '中心' : '配送点' }}
          </el-tag>
          <span class="site-cell__name" :title="row.siteName">{{ row.siteName }}</span>
          <span class="site-cell__no">{{ row.siteNo }}</span>
        </div>
      </template>
    </el-table-column>

    <el-table-column label="坐标" width="108">
      <template #default="{ row }">
        <span class="mono">{{ formatCoordinate(row.coordX, row.coordY) }}</span>
      </template>
    </el-table-column>

    <el-table-column label="重量(kg)" width="118">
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

    <el-table-column label="需求量(件)" width="114">
      <template #default="{ row }">
        <el-input-number
          :model-value="row.demand"
          :min="0"
          :step="1"
          :precision="0"
          size="small"
          controls-position="right"
          :disabled="isCenter(row)"
          style="width: 100%"
          @update:model-value="patchNode(row, { demand: $event })"
        />
      </template>
    </el-table-column>

    <el-table-column label="优先级" width="102">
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

    <el-table-column width="136">
      <template #header>
        <span class="th-label">
          最早到达
          <HelpTip content="按 HH:mm 选择最早可送达时刻，提交规划时自动换算为当日分钟数（例如 07:30 = 450）。" />
        </span>
      </template>
      <template #default="{ row }">
        <div class="time-cell" :class="{ 'time-cell--invalid': isInvalidWindow(row) }">
          <el-time-select
            :model-value="formatWindowClock(row.earliestMinute)"
            start="00:00"
            step="00:15"
            end="24:00"
            :clearable="false"
            size="small"
            placeholder="00:00"
            :disabled="isCenter(row)"
            style="width: 100%"
            @update:model-value="handleWindowChange(row, 'earliestMinute', $event)"
          />
        </div>
      </template>
    </el-table-column>

    <el-table-column width="136">
      <template #header>
        <span class="th-label">
          最晚到达
          <HelpTip content="按 HH:mm 选择最晚可送达时刻，提交规划时自动换算为当日分钟数（例如 21:00 = 1260，24:00 = 1440）。" />
        </span>
      </template>
      <template #default="{ row }">
        <div class="time-cell" :class="{ 'time-cell--invalid': isInvalidWindow(row) }">
          <el-time-select
            :model-value="formatWindowClock(row.latestMinute)"
            start="00:00"
            step="00:15"
            end="24:00"
            :clearable="false"
            size="small"
            placeholder="24:00"
            :disabled="isCenter(row)"
            style="width: 100%"
            @update:model-value="handleWindowChange(row, 'latestMinute', $event)"
          />
        </div>
      </template>
    </el-table-column>

    <el-table-column label="服务时长(min)" width="118">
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
.th-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.time-cell--invalid :deep(.el-select__wrapper) {
  box-shadow: 0 0 0 1px var(--el-color-danger) inset;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
</style>
