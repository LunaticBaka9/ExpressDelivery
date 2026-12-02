<!--
  模块职责：由 schema.columns 驱动的通用实体表格，含状态标签与行操作按钮。
  使用方式：
    <EntityTable
      :columns="schema.columns"
      :rows="pagedRows"
      :row-key="schema.rowKey"
      :loading="loading"
      @edit="openEdit"
      @remove="handleDelete"
    />
  说明：只负责渲染与事件上抛；数据过滤、分页、接口调用均在 CrudPage/composable 中完成。
-->
<script setup>
import { Delete, Edit } from '@element-plus/icons-vue'

defineProps({
  /** 列定义 [{ prop, label, width, minWidth, align, formatter, tagMap, showOverflowTooltip }] */
  columns: { type: Array, required: true },
  /** 当前页数据 */
  rows: { type: Array, default: () => [] },
  /** 行唯一键字段名 */
  rowKey: { type: String, default: 'id' },
  /** 加载状态 */
  loading: { type: Boolean, default: false },
})

const emit = defineEmits(['edit', 'remove'])

/** 从列定义中解析标签配置；未命中时降级为灰色标签 */
function resolveTag(column, value) {
  const tag = column.tagMap?.[value]
  if (!tag) return value === null || value === undefined ? null : { text: String(value), type: 'info' }
  return tag
}

/** 单元格显示文本：优先 formatter，其次原值 */
function cellText(column, row) {
  if (typeof column.formatter === 'function') return column.formatter(row)
  const value = row?.[column.prop]
  return value === null || value === undefined || value === '' ? '-' : value
}
</script>

<template>
  <el-table
    v-loading="loading"
    :data="rows"
    :row-key="rowKey"
    stripe
    style="width: 100%"
  >
    <el-table-column
      v-for="column in columns"
      :key="column.prop"
      :prop="column.prop"
      :label="column.label"
      :width="column.width"
      :min-width="column.minWidth"
      :align="column.align || 'left'"
      :show-overflow-tooltip="column.showOverflowTooltip"
    >
      <template #default="{ row }">
        <el-tag
          v-if="column.tagMap && resolveTag(column, row[column.prop])"
          :type="resolveTag(column, row[column.prop]).type"
          size="small"
          effect="light"
        >
          {{ resolveTag(column, row[column.prop]).text }}
        </el-tag>
        <span v-else>{{ cellText(column, row) }}</span>
      </template>
    </el-table-column>

    <el-table-column label="操作" width="140" align="center" fixed="right">
      <template #default="{ row }">
        <el-button link type="primary" :icon="Edit" @click="emit('edit', row)">编辑</el-button>
        <el-button link type="danger" :icon="Delete" @click="emit('remove', row)">删除</el-button>
      </template>
    </el-table-column>

    <template #empty>
      <el-empty description="暂无数据" :image-size="90" />
    </template>
  </el-table>
</template>
