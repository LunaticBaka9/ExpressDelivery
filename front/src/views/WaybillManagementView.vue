<!--
  模块职责：内部运单管理——按角色和状态执行创建、分配、发货、到站、派送、签收、取消及轨迹查询。
-->
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, View } from '@element-plus/icons-vue'
import { useAuth } from '../composables/use-auth.js'
import { useServices } from '../composables/use-services.js'
import { useAsyncTask } from '../composables/use-async-task.js'
import { useWaybillList } from '../composables/use-waybill-list.js'
import { useWaybillTracking } from '../composables/use-waybill-tracking.js'
import WaybillCreateDialog from '../components/waybill/WaybillCreateDialog.vue'
import WaybillTrackingDrawer from '../components/waybill/WaybillTrackingDrawer.vue'
import { PRIORITY_OPTIONS, PRIORITY_TAG_MAP } from '../features/shared/enums.js'
import {
  getWaybillActions,
  WAYBILL_STATUS_OPTIONS,
  WAYBILL_STATUS_TAG_MAP,
} from '../features/waybill/waybill-meta.js'
import { appConfig } from '../config/app-config.js'
import { formatDateTime, formatNumber } from '../utils/formatters.js'

const ACTION_TEXT = {
  assign: { confirm: '', success: '配送员分配成功' },
  ship: { confirm: '确认该运单已经发货吗？', success: '已确认发货' },
  arrive: { confirm: '', success: '到站登记成功' },
  outForDelivery: { confirm: '确认开始派送该运单吗？', success: '已开始派送' },
  deliver: { confirm: '确认收件人已签收该运单吗？', success: '已确认签收' },
  cancel: { confirm: '确定取消该待发货运单吗？此操作不可恢复。', success: '运单已取消' },
}

const services = useServices()
const { role } = useAuth()
const isAdmin = computed(() => role.value === 'ADMIN')
const canCreate = computed(() => ['ADMIN', 'MERCHANT'].includes(role.value))

const {
  loading,
  error,
  load,
  keyword,
  statusFilter,
  priorityFilter,
  page,
  pageSize,
  filteredItems,
  pagination,
  hasFilters,
} = useWaybillList(() => services.waybills.list())

const {
  data: options,
  loading: optionsLoading,
  error: optionsError,
  run: loadOptions,
} = useAsyncTask(
  () => services.waybills.getOptions(),
  { initialData: { stations: [], customers: [], couriers: [], merchants: [] } },
)

const {
  drawerVisible: trackingVisible,
  waybill: trackingWaybill,
  events: trackingEvents,
  loading: trackingLoading,
  error: trackingError,
  open: openTracking,
  refresh: refreshTracking,
} = useWaybillTracking({
  getDetail: services.waybills.getById,
  getTracking: (waybillNo) => services.waybills.getTracking(waybillNo, 'desc'),
})

const createVisible = ref(false)
const creating = ref(false)
const actionLoadingKey = ref('')
const activeRow = ref(null)
const assignVisible = ref(false)
const assignCourierId = ref(null)
const arriveVisible = ref(false)
const arriveForm = reactive({ stationId: '', description: '' })

onMounted(() => {
  load()
  loadOptions()
})

async function handleRefresh() {
  const [listResult] = await Promise.all([load(), loadOptions()])
  if (listResult.ok) ElMessage.success('运单列表与操作选项已刷新')
  else ElMessage.error(listResult.error?.message || '运单列表刷新失败')
}

async function handleCreate(payload) {
  if (creating.value) return
  creating.value = true
  try {
    await services.waybills.create(payload)
    ElMessage.success('运单创建成功')
    createVisible.value = false
    await load()
  } catch (err) {
    ElMessage.error(err?.message || '运单创建失败')
  } finally {
    creating.value = false
  }
}

function openAssign(row) {
  activeRow.value = row
  assignCourierId.value = row.courierId ?? null
  assignVisible.value = true
}

function openArrive(row) {
  activeRow.value = row
  arriveForm.stationId = ''
  arriveForm.description = ''
  arriveVisible.value = true
}

async function executeAction(action, row, payload) {
  const key = `${action}:${row.waybillNo}`
  if (actionLoadingKey.value) return
  actionLoadingKey.value = key
  try {
    if (action === 'assign') await services.waybills.assign(row.waybillNo, payload)
    else if (action === 'arrive') await services.waybills.arrive(row.waybillNo, payload)
    else await services.waybills[action](row.waybillNo)

    ElMessage.success(ACTION_TEXT[action]?.success || '操作成功')
    if (action === 'assign') assignVisible.value = false
    if (action === 'arrive') arriveVisible.value = false
    await load()
  } catch (err) {
    ElMessage.error(err?.message || '运单操作失败')
  } finally {
    actionLoadingKey.value = ''
  }
}

async function handleAction(action, row) {
  if (action.key === 'assign') {
    openAssign(row)
    return
  }
  if (action.key === 'arrive') {
    openArrive(row)
    return
  }
  try {
    await ElMessageBox.confirm(
      ACTION_TEXT[action.key]?.confirm || `确认执行“${action.label}”吗？`,
      `${action.label} · ${row.waybillNo}`,
      {
        type: action.key === 'cancel' ? 'warning' : 'info',
        confirmButtonText: action.label,
        cancelButtonText: '返回',
      },
    )
  } catch {
    return
  }
  await executeAction(action.key, row)
}

function submitAssign() {
  if (!activeRow.value) return
  if (assignCourierId.value === null || assignCourierId.value === undefined) {
    ElMessage.warning('请选择配送员')
    return
  }
  executeAction('assign', activeRow.value, assignCourierId.value)
}

function submitArrive() {
  if (!activeRow.value) return
  if (!arriveForm.stationId) {
    ElMessage.warning('请选择实际到站站点')
    return
  }
  if (arriveForm.description.trim().length > 200) {
    ElMessage.warning('到站说明不能超过 200 个字符')
    return
  }
  executeAction('arrive', activeRow.value, {
    stationId: arriveForm.stationId,
    description: arriveForm.description.trim(),
  })
}

function optionName(collection, id) {
  if (id === null || id === undefined) return '-'
  const item = options.value?.[collection]?.find((entry) => entry.id === id)
  return item?.username || item?.name || `#${id}`
}
</script>

<template>
  <div class="page-stack">
    <el-card shadow="never" class="panel-card toolbar-card">
      <div class="toolbar">
        <div class="toolbar__filters">
          <el-input
            v-model="keyword"
            :prefix-icon="Search"
            clearable
            class="toolbar__search"
            placeholder="搜索运单号 / 商品 / 站点 / 关联 ID"
          />
          <el-select v-model="statusFilter" clearable class="toolbar__select" placeholder="全部状态">
            <el-option label="全部状态" value="" />
            <el-option
              v-for="option in WAYBILL_STATUS_OPTIONS"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-select v-model="priorityFilter" clearable class="toolbar__select toolbar__select--small" placeholder="全部优先级">
            <el-option label="全部优先级" value="" />
            <el-option
              v-for="option in PRIORITY_OPTIONS"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <span class="toolbar__count">共 {{ filteredItems.length }} 件</span>
        </div>
        <div class="toolbar__actions">
          <el-button :icon="Refresh" :loading="loading || optionsLoading" @click="handleRefresh">
            刷新
          </el-button>
          <el-button
            v-if="canCreate"
            type="primary"
            :icon="Plus"
            @click="createVisible = true"
          >
            新建运单
          </el-button>
        </div>
      </div>
    </el-card>

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="false"
      :title="error.message || '运单列表加载失败'"
      description="请检查网络、登录状态或后台服务后重试。"
    >
      <el-button link type="primary" @click="load">重新加载列表</el-button>
    </el-alert>
    <el-alert
      v-if="optionsError"
      type="warning"
      show-icon
      :closable="false"
      :title="`创建/分配/到站选项加载失败：${optionsError.message || '未知错误'}`"
    >
      <el-button link type="primary" @click="loadOptions">重试选项加载</el-button>
    </el-alert>

    <el-card shadow="never" class="panel-card">
      <el-table
        v-loading="loading"
        :data="pagination.rows"
        row-key="waybillNo"
        stripe
        style="width: 100%"
      >
        <el-table-column prop="waybillNo" label="运单号" min-width="150" fixed="left" />
        <el-table-column prop="productName" label="商品" min-width="120" show-overflow-tooltip />
        <el-table-column label="配送路线" min-width="205" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.originStationName || '-' }} → {{ row.destinationStationName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="最近站点" min-width="130">
          <template #default="{ row }">
            <div class="station-cell">
              <span>{{ row.currentStationName || '暂无站点记录' }}</span>
              <small>{{ formatDateTime(row.updatedAt) }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="112" align="center">
          <template #default="{ row }">
            <el-tag
              :type="WAYBILL_STATUS_TAG_MAP[row.status]?.type || 'info'"
              size="small"
              effect="light"
            >
              {{ WAYBILL_STATUS_TAG_MAP[row.status]?.text || row.status || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="优先级" width="82" align="center">
          <template #default="{ row }">
            <el-tag :type="PRIORITY_TAG_MAP[row.priority]?.type || 'info'" size="small" effect="plain">
              {{ PRIORITY_TAG_MAP[row.priority]?.text || row.priority || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="收件用户" min-width="105">
          <template #default="{ row }">{{ optionName('customers', row.customerId) }}</template>
        </el-table-column>
        <el-table-column label="商家" min-width="105" show-overflow-tooltip>
          <template #default="{ row }">{{ optionName('merchants', row.merchantId) }}</template>
        </el-table-column>
        <el-table-column label="配送员" min-width="105">
          <template #default="{ row }">{{ optionName('couriers', row.courierId) }}</template>
        </el-table-column>
        <el-table-column label="重量" width="90" align="right">
          <template #default="{ row }">{{ formatNumber(row.weight, 2) }} kg</template>
        </el-table-column>
        <el-table-column label="创建时间" width="145">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="330" align="left" fixed="right">
          <template #default="{ row }">
            <div class="waybill-actions">
              <el-button link type="primary" :icon="View" @click="openTracking(row)">
                轨迹
              </el-button>
              <el-button
                v-for="action in getWaybillActions(row, role)"
                :key="action.key"
                link
                :type="action.type"
                :loading="actionLoadingKey === `${action.key}:${row.waybillNo}`"
                :disabled="Boolean(actionLoadingKey)"
                @click="handleAction(action, row)"
              >
                {{ action.label }}
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty
            :description="hasFilters ? '没有符合筛选条件的运单' : '暂无可见运单'"
            :image-size="90"
          />
        </template>
      </el-table>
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

    <WaybillCreateDialog
      v-model="createVisible"
      :options="options"
      :is-admin="isAdmin"
      :options-loading="optionsLoading"
      :loading="creating"
      @submit="handleCreate"
    />

    <el-dialog v-model="assignVisible" title="分配 / 改派配送员" width="480px" append-to-body>
      <el-form label-width="92px">
        <el-form-item label="运单号">
          <span>{{ activeRow?.waybillNo || '-' }}</span>
        </el-form-item>
        <el-form-item label="配送员" required>
          <el-select
            v-model="assignCourierId"
            v-loading="optionsLoading"
            filterable
            placeholder="请选择可用配送员"
            style="width: 100%"
          >
            <el-option
              v-for="courier in options.couriers ?? []"
              :key="courier.id"
              :label="`${courier.username}（#${courier.id}）`"
              :value="courier.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="actionLoadingKey === `assign:${activeRow?.waybillNo}`"
          @click="submitAssign"
        >
          确认分配
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="arriveVisible" title="到站登记" width="520px" append-to-body>
      <el-form label-width="92px">
        <el-form-item label="运单号">
          <span>{{ activeRow?.waybillNo || '-' }}</span>
        </el-form-item>
        <el-form-item label="实际站点" required>
          <el-select
            v-model="arriveForm.stationId"
            v-loading="optionsLoading"
            filterable
            placeholder="请选择实际到站站点"
            style="width: 100%"
          >
            <el-option
              v-for="station in options.stations ?? []"
              :key="station.id"
              :label="`${station.name}（${station.id}）`"
              :value="station.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="到站说明">
          <el-input
            v-model="arriveForm.description"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="留空时由后端生成默认到站说明"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="arriveVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="actionLoadingKey === `arrive:${activeRow?.waybillNo}`"
          @click="submitArrive"
        >
          确认到站
        </el-button>
      </template>
    </el-dialog>

    <WaybillTrackingDrawer
      v-model="trackingVisible"
      :waybill="trackingWaybill"
      :events="trackingEvents"
      :loading="trackingLoading"
      :error="trackingError"
      show-internal
      @refresh="refreshTracking"
    />
  </div>
</template>

<style scoped>
.toolbar,
.toolbar__filters,
.toolbar__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.toolbar {
  justify-content: space-between;
}
.toolbar__search {
  width: 300px;
}
.toolbar__select {
  width: 150px;
}
.toolbar__select--small {
  width: 132px;
}
.toolbar__count {
  color: var(--app-text-tertiary);
  font-size: 13px;
}
.station-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.station-cell small {
  color: var(--app-text-tertiary);
  font-size: 11px;
}
.waybill-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
}
.waybill-actions .el-button {
  margin-left: 0;
}
@media (max-width: 760px) {
  .toolbar__search {
    width: 100%;
  }
  .toolbar__select {
    flex: 1;
  }
}
</style>
