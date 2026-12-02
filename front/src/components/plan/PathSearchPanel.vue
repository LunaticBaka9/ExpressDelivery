<!--
  模块职责：最短路径搜索面板——选择起点/终点/算法，展示路径与距离。
  使用方式：
    <PathSearchPanel :nodes="nodes" :loading="searching" :result="searchResult" :error="searchError"
                     @search="handleSearch" />
  说明：本组件只维护表单输入，搜索请求由 PlanView 通过 usePathSearch 发起。
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { formatDistance, formatDuration } from '../../utils/formatters.js'

const props = defineProps({
  /** 当前场景站点 */
  nodes: { type: Array, default: () => [] },
  /** 搜索中 */
  loading: { type: Boolean, default: false },
  /** 归一化后的搜索结果 { reachable, path, totalDistance, totalTimeMin } */
  result: { type: Object, default: null },
  /** 请求错误（ApiError） */
  error: { type: Object, default: null },
})

const emit = defineEmits(['search'])

const SEARCH_ALGORITHMS = [
  { label: 'Dijkstra', value: 'dijkstra' },
  { label: 'A*', value: 'astar' },
]

const startNo = ref('')
const endNo = ref('')
const algorithm = ref('dijkstra')

const centerNode = computed(() => props.nodes.find((node) => node.siteType === 'CENTER'))
const nodeMap = computed(() => new Map(props.nodes.map((node) => [node.siteNo, node])))

/** 场景变化时自动补全合理的默认起终点 */
watch(
  () => props.nodes,
  (nodes) => {
    if (!nodes.length) return
    if (!startNo.value || !nodes.some((node) => node.siteNo === startNo.value)) {
      startNo.value = centerNode.value?.siteNo ?? nodes[0].siteNo
    }
    if (!endNo.value || !nodes.some((node) => node.siteNo === endNo.value)) {
      endNo.value = nodes.find((node) => node.siteType !== 'CENTER')?.siteNo ?? nodes[0].siteNo
    }
  },
  { immediate: true },
)

/** 路径站点编号 -> 站点名称 */
const pathLabels = computed(() =>
  (props.result?.path ?? []).map((siteNo) => nodeMap.value.get(siteNo)?.siteName ?? siteNo),
)

function handleSearch() {
  emit('search', {
    startNo: startNo.value,
    endNo: endNo.value,
    algorithm: algorithm.value,
  })
}
</script>

<template>
  <el-card shadow="never" class="panel-card">
    <template #header>
      <div class="card-header">
        <span>最短路径搜索（任务 1）</span>
        <span class="card-header__hint">在当前场景路网中搜索两站点间最短路径</span>
      </div>
    </template>

    <el-form inline class="search-form">
      <el-form-item label="起点">
        <el-select v-model="startNo" placeholder="选择起点" style="width: 170px" filterable>
          <el-option
            v-for="node in nodes"
            :key="node.siteNo"
            :label="`${node.siteName} (${node.siteNo})`"
            :value="node.siteNo"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="终点">
        <el-select v-model="endNo" placeholder="选择终点" style="width: 170px" filterable>
          <el-option
            v-for="node in nodes"
            :key="node.siteNo"
            :label="`${node.siteName} (${node.siteNo})`"
            :value="node.siteNo"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="算法">
        <el-radio-group v-model="algorithm">
          <el-radio-button
            v-for="item in SEARCH_ALGORITHMS"
            :key="item.value"
            :value="item.value"
          >
            {{ item.label }}
          </el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" :loading="loading" @click="handleSearch">
          搜索路径
        </el-button>
      </el-form-item>
    </el-form>

    <el-alert
      v-if="error"
      type="error"
      show-icon
      :closable="false"
      :title="error.message"
      description="请确认后端与算法服务已启动。"
    />

    <div v-if="result" class="search-result">
      <el-alert
        v-if="!result.reachable"
        type="warning"
        show-icon
        :closable="false"
        title="起点与终点在当前路网中不可达"
        description="请检查站点连接关系，或在场景页按坐标重新生成路网。"
      />
      <template v-else>
        <div class="search-result__metrics">
          <span>路径长度 <strong>{{ formatDistance(result.totalDistance) }}</strong></span>
          <span>预计通行 <strong>{{ formatDuration(result.totalTimeMin) }}</strong></span>
          <span>途经节点 <strong>{{ result.path.length }}</strong></span>
          <el-tag size="small" effect="plain">算法：{{ result.algorithm }}</el-tag>
        </div>
        <div class="path-chain">
          <template v-for="(label, index) in pathLabels" :key="`${label}-${index}`">
            <el-tag :type="index === 0 || index === pathLabels.length - 1 ? 'primary' : 'info'" effect="light">
              {{ label }}
            </el-tag>
            <span v-if="index < pathLabels.length - 1" class="path-chain__arrow">→</span>
          </template>
        </div>
      </template>
    </div>

    <el-empty
      v-else
      description="选择起点、终点与算法后点击「搜索路径」"
      :image-size="80"
    />
  </el-card>
</template>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
}
.card-header__hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--app-text-tertiary);
}
.search-form {
  margin-top: 4px;
}
.search-result {
  margin-top: 6px;
  padding: 14px 16px;
  border-radius: 10px;
  background: #fbfcfe;
  border: 1px solid var(--app-border);
}
.search-result__metrics {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--app-text-tertiary);
  margin-bottom: 12px;
}
.search-result__metrics strong {
  color: var(--app-text-primary);
}
.path-chain {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.path-chain__arrow {
  color: var(--app-text-tertiary);
}
</style>
