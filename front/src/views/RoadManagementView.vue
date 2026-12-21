<!--
  正式道路状态管理：直接调用后端状态与撤销接口，不与配送规划页的临时场景共享编辑状态。
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, RefreshLeft } from '@element-plus/icons-vue'
import { useServices } from '../composables/use-services.js'
import { useAuth } from '../composables/use-auth.js'
import { formatDateTime, formatNumber } from '../utils/formatters.js'

const services = useServices()
const { role } = useAuth()
const isAdmin = computed(() => role.value === 'ADMIN')
const roads = ref([])
const history = ref({ pendingUndo: [], metrics: {} })
const loading = ref(false)
const actionRoadId = ref(null)
const undoing = ref(false)
const error = ref('')

const pendingUndo = computed(() => (
  Array.isArray(history.value?.pendingUndo) ? history.value.pendingUndo : []
))
const stackDepth = computed(() => (
  history.value?.metrics?.pendingUndoCount ?? pendingUndo.value.length
))

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true
  error.value = ''
  try {
    const [roadData, historyData] = await Promise.all([
      services.roads.list(),
      services.roads.history(),
    ])
    roads.value = Array.isArray(roadData) ? roadData : []
    history.value = historyData ?? { pendingUndo: [], metrics: {} }
  } catch (err) {
    error.value = err?.message || '道路状态或撤销历史加载失败'
  } finally {
    if (showLoading) loading.value = false
  }
}

async function changeStatus(row) {
  if (!isAdmin.value || actionRoadId.value !== null || undoing.value) return
  const nextStatus = row.status === 1 ? 0 : 1
  actionRoadId.value = row.id
  try {
    await services.roads.updateStatus(row.id, nextStatus)
    ElMessage.success(nextStatus === 0 ? '道路已封闭并记录撤销历史' : '道路已恢复通车并记录撤销历史')
    await loadAll(false)
  } catch (err) {
    ElMessage.error(err?.message || '道路状态修改失败')
  } finally {
    actionRoadId.value = null
  }
}

async function undoLast() {
  if (!isAdmin.value || stackDepth.value === 0 || undoing.value || actionRoadId.value !== null) return
  undoing.value = true
  try {
    await services.roads.undo()
    ElMessage.success('已撤销上一次道路状态操作')
    await loadAll(false)
  } catch (err) {
    ElMessage.error(err?.message || '撤销失败，请刷新后重试')
  } finally {
    undoing.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <div class="page-stack">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="本页操作正式道路数据；配送规划页面中的临时道路编辑不会写入此列表。"
    />
    <el-alert v-if="error" type="error" show-icon :closable="false" :title="error">
      <el-button link type="primary" @click="loadAll">重新加载</el-button>
    </el-alert>

    <el-card shadow="never" class="panel-card">
      <div class="road-toolbar">
        <div>
          <strong>正式道路状态</strong>
          <span class="road-toolbar__hint">每次状态变化都会进入后端撤销栈</span>
        </div>
        <div class="road-toolbar__actions">
          <el-tag :type="stackDepth ? 'warning' : 'info'" effect="plain">
            撤销栈深度：{{ stackDepth }}
          </el-tag>
          <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新</el-button>
          <el-button
            v-if="isAdmin"
            type="warning"
            :icon="RefreshLeft"
            :loading="undoing"
            :disabled="stackDepth === 0 || actionRoadId !== null"
            @click="undoLast"
          >
            撤销上一次操作
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" class="panel-card">
      <el-table v-loading="loading" :data="roads" row-key="id" stripe>
        <el-table-column prop="id" label="道路 ID" width="90" />
        <el-table-column label="道路端点" min-width="220">
          <template #default="{ row }">
            <strong>{{ row.fromSiteNo }} ↔ {{ row.toSiteNo }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="距离" width="120" align="right">
          <template #default="{ row }">{{ formatNumber(row.distance, 2) }} km</template>
        </el-table-column>
        <el-table-column label="当前状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '通车' : '封路' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="130" align="center">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              :loading="actionRoadId === row.id"
              :disabled="undoing || (actionRoadId !== null && actionRoadId !== row.id)"
              @click="changeStatus(row)"
            >
              {{ row.status === 1 ? '封路' : '通车' }}
            </el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="暂无正式道路数据" :image-size="85" /></template>
      </el-table>
    </el-card>

    <el-card shadow="never" class="panel-card">
      <template #header><strong>撤销历史（栈顶 → 栈底）</strong></template>
      <el-table :data="pendingUndo" size="small" max-height="320">
        <el-table-column label="位置" width="90">
          <template #default="{ $index }">{{ $index === 0 ? '栈顶' : `第 ${$index + 1} 层` }}</template>
        </el-table-column>
        <el-table-column prop="roadId" label="道路 ID" width="100" />
        <el-table-column label="道路端点" min-width="180">
          <template #default="{ row }">{{ row.fromSiteNo }} ↔ {{ row.toSiteNo }}</template>
        </el-table-column>
        <el-table-column label="撤销后恢复状态" width="150">
          <template #default="{ row }">
            <el-tag size="small" :type="row.previousStatus === 1 ? 'success' : 'danger'">
              {{ row.previousStatus === 1 ? '通车' : '封路' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.changedAt) }}</template>
        </el-table-column>
        <template #empty><el-empty description="暂无撤销历史，只能查看不能执行撤销" :image-size="75" /></template>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.road-toolbar,
.road-toolbar__actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.road-toolbar {
  justify-content: space-between;
}
.road-toolbar__hint {
  margin-left: 12px;
  color: var(--app-text-secondary);
  font-size: 13px;
}
@media (max-width: 720px) {
  .road-toolbar__hint {
    display: block;
    margin: 6px 0 0;
  }
}
</style>
