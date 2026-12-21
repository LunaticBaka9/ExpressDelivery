<!--
  模块职责：通用实体 CRUD 页面装配层——组合工具栏、表格、表单弹窗、Excel 导入导出与 CRUD 状态。
  使用方式：
    <CrudPage :schema="centerSchema" :api="services.centers" />
  分层说明：
    - UI：CrudToolbar / EntityTable / EntityFormDialog；
    - 状态与流程：use-crud-resource（加载、新增、修改、删除）；
    - 数据访问：注入的 api 适配器与 services.dataTransfer（Excel 导入导出）。
  本组件只负责编排与交互反馈，不包含接口细节与业务规则。
-->
<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { appConfig } from '../../config/app-config.js'
import { useCrudResource } from '../../composables/use-crud-resource.js'
import { useServices } from '../../composables/use-services.js'
import { filterRowsByFilters, filterRowsByKeyword, paginateRows } from '../../utils/row-utils.js'
import { triggerBlobDownload } from '../../utils/file-download.js'
import CrudToolbar from './CrudToolbar.vue'
import EntityTable from './EntityTable.vue'
import EntityFormDialog from './EntityFormDialog.vue'

/** 后端 /api/data 支持 Excel 导入导出的实体键集合 */
const EXCEL_SUPPORTED_ENTITIES = new Set(['users', 'centers', 'merchants', 'products'])

const props = defineProps({
  /** 实体元数据（key/title/subtitle/columns/fields/filters/defaults/beforeSubmit） */
  schema: { type: Object, required: true },
  /** 数据访问适配器：{ list, create, update, remove } */
  api: { type: Object, required: true },
  /** 可选：自定义数据交换适配器（默认使用容器中的 services.dataTransfer） */
  dataTransferApi: { type: Object, default: null },
})

const services = useServices()
const transferApi = computed(() => props.dataTransferApi ?? services?.dataTransfer ?? null)
const enableExcel = computed(() =>
  Boolean(transferApi.value && EXCEL_SUPPORTED_ENTITIES.has(props.schema?.key)),
)

const {
  items,
  loading,
  saving,
  error,
  load,
  create,
  update,
  remove,
  clearError,
} = useCrudResource(props.api)

const keyword = ref('')
const filterValues = reactive({})
const page = ref(1)
const pageSize = ref(appConfig.table.pageSize)
const dialogVisible = ref(false)
const editingRow = ref(null)
const importing = ref(false)
const exporting = ref(false)

const filteredRows = computed(() => {
  const byKeyword = filterRowsByKeyword(items.value, keyword.value, props.schema.searchKeys)
  return filterRowsByFilters(byKeyword, props.schema.filters, filterValues)
})
const pagination = computed(() => paginateRows(filteredRows.value, page.value, pageSize.value))

const dialogTitle = computed(() =>
  editingRow.value ? `编辑${props.schema.title}` : `新增${props.schema.title}`,
)
const dialogModel = computed(() =>
  editingRow.value
    ? { ...props.schema.defaults, ...editingRow.value }
    : { ...props.schema.defaults },
)

watch([keyword, () => pageSize.value], () => {
  page.value = 1
})
watch(filterValues, () => {
  page.value = 1
})

onMounted(() => {
  load()
})

function handleFilter(prop, value) {
  filterValues[prop] = value
}

function openCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

function openEdit(row) {
  editingRow.value = row
  dialogVisible.value = true
}

/** 提交表单：交给 schema.beforeSubmit 清洗后调用对应写操作 */
async function handleSubmit(payload) {
  const prepared = props.schema.beforeSubmit
    ? props.schema.beforeSubmit(payload, editingRow.value)
    : payload
  const result = editingRow.value
    ? await update(editingRow.value.id, prepared)
    : await create(prepared)

  if (result.ok) {
    ElMessage.success(editingRow.value ? '修改成功' : '新增成功')
    dialogVisible.value = false
    return
  }
  ElMessage.error(result.error?.message || '保存失败')
}

/** 删除前二次确认；确认框属于 UI 交互，故放在组件层 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.name || row.username || row.id}」吗？此操作不可恢复。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return // 用户取消
  }
  const result = await remove(row.id)
  if (result.ok) {
    ElMessage.success('删除成功')
  } else {
    ElMessage.error(result.error?.message || '删除失败')
  }
}

/** 导出当前管理模块数据为 Excel (.xlsx) */
async function handleExportExcel() {
  if (!enableExcel.value || exporting.value) return
  exporting.value = true
  try {
    const { blob } = await transferApi.value.exportExcel(props.schema.key)
    const moduleName = String(props.schema.title || props.schema.key).replace(/管理$/, '')
    const downloadName = `${moduleName}表.xlsx`
    triggerBlobDownload(blob, downloadName)
    ElMessage.success(`已导出 ${downloadName}`)
  } catch (err) {
    ElMessage.error(err?.message || '导出 Excel 失败')
  } finally {
    exporting.value = false
  }
}

/** 从 Excel (.xlsx) 导入数据到当前管理模块并刷新列表 */
async function handleImportExcel(file) {
  if (!enableExcel.value || importing.value || !file) return
  if (!file.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.warning('请上传 .xlsx 格式的 Excel 文件（可先点击「导出 Excel」获取模板）')
    return
  }

  importing.value = true
  try {
    const summary = await transferApi.value.importExcel(props.schema.key, file)
    await load()

    const importedCount = summary?.importedCount ?? 0
    const updatedCount = summary?.updatedCount ?? 0
    const skippedCount = summary?.skippedCount ?? 0
    const errors = Array.isArray(summary?.errors) ? summary.errors : []

    if (errors.length > 0) {
      const preview = errors.slice(0, 8).join('\n')
      const more = errors.length > 8 ? `\n……其余 ${errors.length - 8} 条错误已省略` : ''
      await ElMessageBox.alert(
        `新增 ${importedCount} 条，更新 ${updatedCount} 条，跳过 ${skippedCount} 条。\n\n以下行导入失败：\n${preview}${more}`,
        'Excel 导入完成（部分行存在错误）',
        { type: 'warning', confirmButtonText: '知道了' },
      )
    } else {
      const skippedText = skippedCount > 0 ? `，跳过 ${skippedCount} 条` : ''
      ElMessage.success(`Excel 导入完成：新增 ${importedCount} 条，更新 ${updatedCount} 条${skippedText}`)
    }
  } catch (err) {
    ElMessage.error(err?.message || '导入 Excel 失败')
  } finally {
    importing.value = false
  }
}
</script>

<template>
  <div class="page-stack">
    <CrudToolbar
      :schema="schema"
      :keyword="keyword"
      :filter-values="filterValues"
      :total="filteredRows.length"
      :loading="loading"
      :enable-excel="enableExcel"
      :importing="importing"
      :exporting="exporting"
      @update:keyword="keyword = $event"
      @update:filter="handleFilter"
      @import-excel="handleImportExcel"
      @export-excel="handleExportExcel"
      @refresh="load()"
      @create="openCreate"
    />

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="true"
      :title="error.message"
      description="数据加载失败，请确认后台服务与数据库连接正常后重试。"
      @close="clearError"
    />

    <el-card shadow="never" class="panel-card">
      <EntityTable
        :columns="schema.columns"
        :rows="pagination.rows"
        :row-key="schema.rowKey"
        :loading="loading"
        @edit="openEdit"
        @remove="handleDelete"
      />
      <div class="table-footer">
        <span class="table-total">共 {{ pagination.total }} 条记录</span>
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="pagination.total"
          :page-sizes="appConfig.table.pageSizes"
          background
          layout="sizes, prev, pager, next"
        />
      </div>
    </el-card>

    <EntityFormDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      :fields="schema.fields"
      :model="dialogModel"
      :loading="saving"
      @submit="handleSubmit"
    />
  </div>
</template>
