<!--
  模块职责：CRUD 页面工具栏（关键字搜索、条件筛选、Excel 导入/导出、刷新、新增），纯 UI + 事件上抛。
  使用方式：
    <CrudToolbar
      :schema="centerSchema"
      :keyword="keyword"
      :filter-values="filterValues"
      :total="filteredRows.length"
      :loading="loading"
      :enable-excel="true"
      :importing="importing"
      :exporting="exporting"
      @update:keyword="keyword = $event"
      @update:filter="handleFilter"
      @import-excel="handleImportExcel"
      @export-excel="handleExportExcel"
      @refresh="load"
      @create="openCreate"
    />
  说明：不直接调用接口，所有动作通过事件交给 CrudPage 处理。
-->
<script setup>
import { computed, ref } from 'vue'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'

const props = defineProps({
  /** 实体元数据（标题、筛选项、搜索字段） */
  schema: { type: Object, required: true },
  /** 关键字 */
  keyword: { type: String, default: '' },
  /** 各筛选项当前值，例如 { status: 1 } */
  filterValues: { type: Object, default: () => ({}) },
  /** 过滤后的总条数 */
  total: { type: Number, default: 0 },
  /** 列表加载中 */
  loading: { type: Boolean, default: false },
  /** 是否显示 Excel 导入/导出按钮 */
  enableExcel: { type: Boolean, default: false },
  /** Excel 导入中 */
  importing: { type: Boolean, default: false },
  /** Excel 导出中 */
  exporting: { type: Boolean, default: false },
})

const emit = defineEmits([
  'update:keyword',
  'update:filter',
  'refresh',
  'create',
  'import-excel',
  'export-excel',
])

const fileInputRef = ref(null)

const filters = computed(() => props.schema.filters ?? [])
const placeholder = computed(
  () => props.schema.searchPlaceholder || `搜索${props.schema.searchKeys?.join(' / ') || '关键字'}`,
)

function openFilePicker() {
  fileInputRef.value?.click()
}

function handleFileChange(event) {
  const input = event.target
  const file = input?.files?.[0]
  if (input) {
    input.value = ''
  }
  if (file) {
    emit('import-excel', file)
  }
}
</script>

<template>
  <el-card shadow="never" class="panel-card toolbar-card">
    <div class="toolbar">
      <div class="toolbar__filters">
        <el-input
          :model-value="keyword"
          :placeholder="placeholder"
          clearable
          class="toolbar__search"
          @update:model-value="emit('update:keyword', $event)"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>

        <el-select
          v-for="filter in filters"
          :key="filter.prop"
          :model-value="filterValues[filter.prop] ?? null"
          :placeholder="filter.label"
          clearable
          class="toolbar__select"
          @update:model-value="emit('update:filter', filter.prop, $event)"
        >
          <el-option label="全部" value="" />
          <el-option
            v-for="option in filter.options"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>

        <span class="toolbar__count">共 {{ total }} 条</span>
      </div>

      <div class="toolbar__actions">
        <input
          v-if="enableExcel"
          ref="fileInputRef"
          type="file"
          accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          class="toolbar__file-input"
          @change="handleFileChange"
        />
        <el-button
          v-if="enableExcel"
          :icon="Upload"
          :loading="importing"
          @click="openFilePicker"
        >
          导入 Excel
        </el-button>
        <el-button
          v-if="enableExcel"
          :icon="Download"
          :loading="exporting"
          @click="emit('export-excel')"
        >
          导出 Excel
        </el-button>
        <el-button :icon="Refresh" :loading="loading" @click="emit('refresh')">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="emit('create')">新增</el-button>
      </div>
    </div>
  </el-card>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.toolbar__filters,
.toolbar__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.toolbar__file-input {
  display: none;
}
.toolbar__search { width: 260px; }
.toolbar__select { width: 132px; }
.toolbar__count {
  font-size: 13px;
  color: var(--app-text-tertiary);
}
@media (max-width: 720px) {
  .toolbar__search { width: 100%; }
  .toolbar__select { flex: 1; }
}
</style>
