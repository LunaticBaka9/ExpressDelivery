<!--
  模块职责：顾客“我的包裹”页面——本人运单检索、状态筛选、刷新与物流轨迹查看。
-->
<script setup>
import { onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search, View } from '@element-plus/icons-vue'
import { useServices } from '../composables/use-services.js'
import { useWaybillList } from '../composables/use-waybill-list.js'
import { useWaybillTracking } from '../composables/use-waybill-tracking.js'
import WaybillTrackingDrawer from '../components/waybill/WaybillTrackingDrawer.vue'
import { PRIORITY_OPTIONS, PRIORITY_TAG_MAP } from '../features/shared/enums.js'
import {
  WAYBILL_STATUS_OPTIONS,
  WAYBILL_STATUS_TAG_MAP,
} from '../features/waybill/waybill-meta.js'
import { appConfig } from '../config/app-config.js'
import { formatDateTime, formatNumber } from '../utils/formatters.js'

const services = useServices()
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
} = useWaybillList(() => services.waybills.listMy())

const {
  drawerVisible: trackingVisible,
  waybill: trackingWaybill,
  events: trackingEvents,
  loading: trackingLoading,
  error: trackingError,
  open: openTracking,
  refresh: refreshTracking,
} = useWaybillTracking({
  getDetail: services.waybills.getMy,
  getTracking: services.waybills.getMyTracking,
})

onMounted(() => load())

async function handleRefresh() {
  const result = await load()
  if (result.ok) ElMessage.success('包裹列表已刷新')
  else ElMessage.error(result.error?.message || '包裹列表刷新失败')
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
            placeholder="搜索运单号 / 商品 / 站点"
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
        <el-button :icon="Refresh" :loading="loading" @click="handleRefresh">
          刷新
        </el-button>
      </div>
    </el-card>

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="false"
      :title="error.message || '包裹列表加载失败'"
      description="请检查网络或后台服务后重试。"
    >
      <el-button link type="primary" @click="load">重新加载</el-button>
    </el-alert>

    <el-card shadow="never" class="panel-card">
      <el-table
        v-loading="loading"
        :data="pagination.rows"
        row-key="waybillNo"
        stripe
        style="width: 100%"
      >
        <el-table-column prop="waybillNo" label="运单号" min-width="155" fixed="left" />
        <el-table-column
          prop="productName"
          label="商品"
          min-width="130"
          show-overflow-tooltip
        />
        <el-table-column label="配送路线" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.originStationName || '-' }} → {{ row.destinationStationName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="最近站点" min-width="140">
          <template #default="{ row }">
            <div class="station-cell">
              <span>{{ row.currentStationName || '暂无站点记录' }}</span>
              <small>{{ formatDateTime(row.updatedAt) }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="115" align="center">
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
        <el-table-column label="优先级" width="88" align="center">
          <template #default="{ row }">
            <el-tag
              :type="PRIORITY_TAG_MAP[row.priority]?.type || 'info'"
              size="small"
              effect="plain"
            >
              {{ PRIORITY_TAG_MAP[row.priority]?.text || row.priority || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="重量" width="95" align="right">
          <template #default="{ row }">{{ formatNumber(row.weight, 2) }} kg</template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="112" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="View" @click="openTracking(row)">
              物流轨迹
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty
            :description="hasFilters ? '没有符合筛选条件的包裹' : '暂无包裹'"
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

    <WaybillTrackingDrawer
      v-model="trackingVisible"
      :waybill="trackingWaybill"
      :events="trackingEvents"
      :loading="trackingLoading"
      :error="trackingError"
      @refresh="refreshTracking"
    />
  </div>
</template>

<style scoped>
.toolbar,
.toolbar__filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.toolbar {
  justify-content: space-between;
}
.toolbar__search {
  width: 270px;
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
@media (max-width: 720px) {
  .toolbar__search {
    width: 100%;
  }
  .toolbar__select {
    flex: 1;
  }
}
</style>
