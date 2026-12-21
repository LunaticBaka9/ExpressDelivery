<!--
  模块职责：规划数据来源选择器——选择配送中心与配送点，支持刷新数据、加载示例场景。
  使用方式：
    <ReferenceSelector
      :centers="centers" :merchants="merchants"
      :center-id="centerId" :merchant-ids="merchantIds"
      :loading="referenceLoading" :error="referenceError" :sample-mode="isSample"
      @update:center-id="handleCenterChange"
      @update:merchant-ids="handleMerchantsChange"
      @reload="loadReferenceData"
      @apply-sample="handleSample"
    />
  说明：纯 UI 组件，不加载数据、不生成场景；选择结果以事件抛给 PlanView。
-->
<script setup>
import { computed } from 'vue'
import { hasCoordinate } from '../../domain/plan/site-factory.js'
import { PRIORITY_OPTIONS } from '../../features/shared/enums.js'
import HelpTip from '../common/HelpTip.vue'

const props = defineProps({
  /** 配送中心列表 */
  centers: { type: Array, default: () => [] },
  /** 商家列表 */
  merchants: { type: Array, default: () => [] },
  /** 当前选中的配送中心 ID */
  centerId: { type: [Number, String], default: null },
  /** 当前选中的商家 ID 列表 */
  merchantIds: { type: Array, default: () => [] },
  /** 参考数据加载中 */
  loading: { type: Boolean, default: false },
  /** 参考数据加载错误（ApiError） */
  error: { type: Object, default: null },
  /** 当前是否使用内置示例场景 */
  sampleMode: { type: Boolean, default: false },
})

const emit = defineEmits(['update:centerId', 'update:merchantIds', 'reload', 'apply-sample'])

/** 仅展示与当前中心关联（或未归属）的商家，便于勾选 */
const selectableMerchants = computed(() =>
  props.merchants.filter(
    (merchant) =>
      props.centerId === null ||
      merchant.centerId === null ||
      merchant.centerId === undefined ||
      merchant.centerId === props.centerId,
  ),
)

const priorityLabel = (level) =>
  PRIORITY_OPTIONS.find((option) => option.value === level)?.label ?? '普通'

const merchantLabel = (merchant) => {
  const parts = [merchant.name]
  if (merchant.priorityLevel === 3) parts.push('VIP')
  if (!hasCoordinate(merchant)) parts.push('缺少坐标')
  if (merchant.status === 0) parts.push('休息中')
  return parts.join(' · ')
}
</script>

<template>
  <el-card shadow="never" class="panel-card">
    <template #header>
      <div class="card-header">
        <span class="card-header__title">
          ① 场景数据来源
          <HelpTip
            content="商家会按坐标与营业时间自动转换为配送点；无坐标或已停用的商家不会参与规划。站点重量、优先级与时间窗可在下方站点表中微调。"
          />
        </span>
        <div class="card-header__actions">
          <el-button link :loading="loading" @click="emit('reload')">刷新数据</el-button>
          <el-button link type="primary" @click="emit('apply-sample')">加载示例场景</el-button>
        </div>
      </div>
    </template>

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="false"
      :title="error.message"
      description="可点击「加载示例场景」体验规划流程，或启动后端后刷新数据。"
      class="selector-alert"
    />
    <el-alert
      v-if="sampleMode"
      type="success"
      show-icon
      :closable="false"
      title="当前使用内置示例场景（1 个中心 + 8 个配送点）"
      class="selector-alert"
    />

    <el-form label-position="top" class="selector-form">
      <el-form-item label="配送中心（规划起点）">
        <el-select
          :model-value="centerId"
          placeholder="请选择配送中心"
          style="width: 100%"
          :loading="loading"
          @update:model-value="emit('update:centerId', $event)"
        >
          <el-option
            v-for="center in centers"
            :key="center.id"
            :label="`${center.name}${center.code ? `（${center.code}）` : ''}`"
            :value="center.id"
            :disabled="center.status === 0"
          >
            <span>{{ center.name }}</span>
            <span class="option-hint">
              {{ center.status === 0 ? ' · 已停用' : ` · ${center.vehicleCount ?? 0} 辆车` }}
            </span>
          </el-option>
          <template #empty>
            <el-empty description="暂无配送中心数据" :image-size="60" />
          </template>
        </el-select>
      </el-form-item>

      <el-form-item :label="`配送点（已选 ${merchantIds.length} / ${selectableMerchants.length}）`">
        <el-select
          :model-value="merchantIds"
          multiple
          collapse-tags
          collapse-tags-tooltip
          filterable
          placeholder="选择参与本次配送的商家"
          style="width: 100%"
          @update:model-value="emit('update:merchantIds', $event)"
        >
          <el-option
            v-for="merchant in selectableMerchants"
            :key="merchant.id"
            :label="merchantLabel(merchant)"
            :value="merchant.id"
            :disabled="!hasCoordinate(merchant) || merchant.status === 0"
          >
            <span>{{ merchant.name }}</span>
            <span class="option-hint"> · {{ priorityLabel(merchant.priorityLevel) }}</span>
          </el-option>
          <template #empty>
            <el-empty description="当前中心下暂无商家" :image-size="60" />
          </template>
        </el-select>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-weight: 600;
}
.card-header__title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.card-header__actions {
  display: flex;
  align-items: center;
  gap: 4px;
}
.selector-alert {
  margin-bottom: 12px;
}
.selector-form :deep(.el-form-item:last-child) {
  margin-bottom: 0;
}
.option-hint {
  color: var(--app-text-tertiary);
  font-size: 12px;
}
</style>
