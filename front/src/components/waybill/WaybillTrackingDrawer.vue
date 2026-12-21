<!--
  模块职责：顾客/内部共用的运单详情与物流抽屉；只展示数据并上抛关闭、刷新事件。
-->
<script setup>
import { computed } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { PRIORITY_TAG_MAP } from '../../features/shared/enums.js'
import {
  TRACKING_EVENT_TAG_MAP,
  WAYBILL_STATUS_TAG_MAP,
} from '../../features/waybill/waybill-meta.js'
import { formatDateTime, formatNumber } from '../../utils/formatters.js'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  waybill: { type: Object, default: null },
  events: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  error: { type: [Object, String], default: null },
  showInternal: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'refresh'])

const title = computed(() => props.waybill?.waybillNo
  ? `物流轨迹 · ${props.waybill.waybillNo}`
  : '物流轨迹')
const errorMessage = computed(() => props.error?.message || props.error || '')

function eventMeta(event) {
  return TRACKING_EVENT_TAG_MAP[event?.eventType]
    ?? { text: event?.eventType || '物流更新', type: 'info' }
}
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    :title="title"
    size="520px"
    class="tracking-drawer"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="waybill" class="tracking-content">
      <el-descriptions :column="2" border size="small" class="tracking-summary">
        <el-descriptions-item label="商品" :span="2">
          {{ waybill.productName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag
            :type="WAYBILL_STATUS_TAG_MAP[waybill.status]?.type || 'info'"
            size="small"
            effect="light"
          >
            {{ WAYBILL_STATUS_TAG_MAP[waybill.status]?.text || waybill.status || '-' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="优先级">
          <el-tag
            :type="PRIORITY_TAG_MAP[waybill.priority]?.type || 'info'"
            size="small"
            effect="plain"
          >
            {{ PRIORITY_TAG_MAP[waybill.priority]?.text || waybill.priority || '-' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="发货站点">
          {{ waybill.originStationName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="目的站点">
          {{ waybill.destinationStationName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="最近站点" :span="2">
          {{ waybill.currentStationName || '暂无站点记录' }}
        </el-descriptions-item>
        <el-descriptions-item label="重量">
          {{ formatNumber(waybill.weight, 2) }} kg
        </el-descriptions-item>
        <el-descriptions-item label="更新时间">
          {{ formatDateTime(waybill.updatedAt) }}
        </el-descriptions-item>
        <template v-if="showInternal">
          <el-descriptions-item label="收件用户 ID">
            {{ waybill.customerId ?? '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="商家 / 配送员 ID">
            {{ waybill.merchantId ?? '-' }} / {{ waybill.courierId ?? '-' }}
          </el-descriptions-item>
        </template>
      </el-descriptions>

      <div class="tracking-toolbar">
        <span>物流记录（最新在前）</span>
        <el-button
          link
          type="primary"
          :icon="Refresh"
          :loading="loading"
          @click="emit('refresh')"
        >
          刷新轨迹
        </el-button>
      </div>

      <el-alert
        v-if="errorMessage"
        type="error"
        show-icon
        :closable="false"
        :title="errorMessage"
        class="tracking-alert"
      >
        <el-button link type="primary" @click="emit('refresh')">重新加载</el-button>
      </el-alert>

      <el-skeleton v-if="loading" :rows="6" animated />
      <el-timeline v-else-if="events.length" class="tracking-timeline">
        <el-timeline-item
          v-for="(event, index) in events"
          :key="event.id ?? `${event.createdAt}-${index}`"
          :timestamp="formatDateTime(event.createdAt)"
          :type="eventMeta(event).type"
          :hollow="index !== 0"
          placement="top"
        >
          <div class="tracking-event">
            <div class="tracking-event__headline">
              <strong>{{ eventMeta(event).text }}</strong>
              <el-tag size="small" effect="plain">
                {{ event.stationName || '未记录站点' }}
              </el-tag>
            </div>
            <p>{{ event.description || '暂无补充说明' }}</p>
            <span v-if="showInternal && event.operatorId !== null && event.operatorId !== undefined">
              操作人 ID：{{ event.operatorId }}
            </span>
          </div>
        </el-timeline-item>
      </el-timeline>
      <el-empty
        v-else-if="!errorMessage"
        description="暂无物流轨迹"
        :image-size="88"
      />
    </div>
    <el-empty v-else description="请选择一笔运单" :image-size="88" />
  </el-drawer>
</template>

<style scoped>
.tracking-content {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.tracking-summary {
  width: 100%;
}
.tracking-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--app-border);
  font-weight: 600;
}
.tracking-alert {
  border-radius: 0;
}
.tracking-timeline {
  padding: 4px 2px 0;
}
.tracking-event {
  padding: 12px 14px;
  border: 1px solid var(--app-border);
  background: #fbfcfe;
}
.tracking-event__headline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  color: var(--app-text-primary);
}
.tracking-event p {
  margin-top: 8px;
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}
.tracking-event > span {
  display: block;
  margin-top: 8px;
  color: var(--app-text-tertiary);
  font-size: 12px;
}
@media (max-width: 560px) {
  .tracking-summary {
    display: block;
    overflow-x: auto;
  }
}
</style>
