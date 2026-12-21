<!--
  物流双向链表可视化：节点和前后关系直接由当前运单的正序事件链表计算。
-->
<script setup>
import { computed } from 'vue'
import { TRACKING_EVENT_TAG_MAP } from '../../features/waybill/waybill-meta.js'

const props = defineProps({
  events: { type: Array, default: () => [] },
})

const nodes = computed(() => {
  const events = Array.isArray(props.events) ? props.events : []
  return events.map((event, index) => {
    const previous = events[index - 1] ?? null
    const next = events[index + 1] ?? null
    return {
      ...event,
      key: event?.id ?? `index-${index}`,
      previousKey: previous?.id ?? null,
      nextKey: next?.id ?? null,
      isHead: index === 0,
      isTail: index === events.length - 1,
    }
  })
})

const forwardText = computed(() => nodes.value.map((node) => eventLabel(node)).join(' → '))
const backwardText = computed(() => [...nodes.value].reverse().map((node) => eventLabel(node)).join(' → '))

function eventLabel(event) {
  return TRACKING_EVENT_TAG_MAP[event?.eventType]?.text || event?.eventType || '物流事件'
}
</script>

<template>
  <div class="chain-view">
    <div v-if="nodes.length" class="chain-scroll">
      <div class="chain-track">
        <template v-for="(node, index) in nodes" :key="node.key">
          <article class="chain-node" data-testid="chain-node">
          <div class="chain-node__badges">
            <el-tag v-if="node.isHead" size="small" type="success">头节点 HEAD</el-tag>
            <el-tag v-if="node.isTail" size="small" type="warning">尾节点 TAIL</el-tag>
          </div>
          <strong>{{ eventLabel(node) }}</strong>
          <span class="chain-node__id">事件 ID：{{ node.id ?? '-' }}</span>
          <span>{{ node.stationName || '未记录站点' }}</span>
          <p>{{ node.description || '暂无说明' }}</p>
          <div class="chain-node__links">
            <span>prev：{{ node.previousKey ?? '头哨兵' }}</span>
            <span>next：{{ node.nextKey ?? '尾哨兵' }}</span>
          </div>
          </article>
          <div v-if="index < nodes.length - 1" class="chain-arrow" aria-label="双向前后继连接">
            <span>⇄</span>
            <small>prev / next</small>
          </div>
        </template>
      </div>
    </div>
    <el-empty v-else description="当前运单暂无物流事件节点" :image-size="80" />

    <div v-if="nodes.length" class="chain-traversals">
      <div>
        <strong>正序遍历（头 → 尾）</strong>
        <p>{{ forwardText }}</p>
      </div>
      <div>
        <strong>反向遍历（尾 → 头）</strong>
        <p>{{ backwardText }}</p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.chain-view {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.chain-scroll {
  overflow-x: auto;
  padding: 6px 2px 14px;
}
.chain-track {
  display: flex;
  align-items: stretch;
  width: max-content;
  min-width: 100%;
}
.chain-node {
  display: flex;
  flex-direction: column;
  gap: 7px;
  width: 210px;
  min-height: 205px;
  padding: 15px;
  border: 1px solid #bfdbfe;
  border-top: 3px solid #2563eb;
  background: #f8fbff;
}
.chain-node__badges {
  display: flex;
  gap: 5px;
  min-height: 24px;
  flex-wrap: wrap;
}
.chain-node__id,
.chain-node > span {
  color: var(--app-text-secondary);
  font-size: 12px;
}
.chain-node p {
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.5;
}
.chain-node__links {
  display: flex;
  flex-direction: column;
  gap: 3px;
  margin-top: auto;
  padding-top: 8px;
  border-top: 1px dashed #bfdbfe;
  color: #1d4ed8;
  font-family: monospace;
  font-size: 12px;
}
.chain-arrow {
  display: flex;
  flex: none;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 76px;
  color: #2563eb;
}
.chain-arrow span {
  font-size: 34px;
  line-height: 1;
}
.chain-arrow small {
  margin-top: 7px;
  color: var(--app-text-tertiary);
}
.chain-traversals {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.chain-traversals > div {
  padding: 14px;
  border: 1px solid var(--app-border);
  background: #fff;
}
.chain-traversals p {
  margin-top: 8px;
  color: var(--app-text-secondary);
  line-height: 1.7;
}
@media (max-width: 760px) {
  .chain-traversals {
    grid-template-columns: 1fr;
  }
}
</style>
