<!--
  模块职责：通用实体 CRUD 页面装配层——组合工具栏、表格、表单弹窗与 CRUD 状态。
  使用方式：
    <CrudPage :schema="centerSchema" :api="services.centers" />
  分层说明：
    - UI：CrudToolbar / EntityTable / EntityFormDialog；
    - 状态与流程：use-crud-resource（加载、新增、修改、删除）；
    - 数据访问：注入的 api 适配器（真实实现来自 services 容器）。
  本组件只负责三者编排，不包含接口细节与业务规则。
-->
<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { appConfig } from '../../config/app-config.js'
import { useCrudResource } from '../../composables/use-crud-resource.js'
import { filterRowsByFilters, filterRowsByKeyword, paginateRows } from '../../utils/row-utils.js'
import CrudToolbar from './CrudToolbar.vue'
import EntityTable from './EntityTable.vue'
import EntityFormDialog from './EntityFormDialog.vue'

const props = defineProps({
  /** 实体元数据（title/subtitle/columns/fields/filters/defaults/beforeSubmit） */
  schema: { type: Object, required: true },
  /** 数据访问适配器：{ list, create, update, remove } */
  api: { type: Object, required: true },
})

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
</script>

<template>
  <div class="page-stack">
    <CrudToolbar
      :schema="schema"
      :keyword="keyword"
      :filter-values="filterValues"
      :total="filteredRows.length"
      :loading="loading"
      @update:keyword="keyword = $event"
      @update:filter="handleFilter"
      @refresh="load()"
      @create="openCreate"
    />

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="true"
      :title="error.message"
      description="请确认 Spring Boot 后端已启动（默认 http://localhost:8080），且数据库连接正常。"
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
