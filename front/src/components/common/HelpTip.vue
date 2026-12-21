<!--
  模块职责：统一的问号提示图标组件，将较长的参数/规则说明收纳到悬停 Tooltip 中。
-->
<script setup>
import { QuestionFilled } from '@element-plus/icons-vue'

defineProps({
  /** 纯文本提示内容（也支持通过 #content 插槽传入富文本） */
  content: { type: String, default: '' },
  /** Tooltip 弹出位置 */
  placement: { type: String, default: 'top' },
  /** 最大宽度（px） */
  maxWidth: { type: Number, default: 280 },
})
</script>

<template>
  <el-tooltip :placement="placement" effect="dark" :show-after="120">
    <template #content>
      <div class="help-tip__content" :style="{ maxWidth: `${maxWidth}px` }">
        <slot name="content">{{ content }}</slot>
      </div>
    </template>
    <el-icon class="help-tip__icon" aria-label="说明提示">
      <QuestionFilled />
    </el-icon>
  </el-tooltip>
</template>

<style scoped>
.help-tip__icon {
  font-size: 14px;
  color: var(--app-text-tertiary);
  cursor: help;
  vertical-align: middle;
  transition: color 0.15s ease;
  flex-shrink: 0;
}
.help-tip__icon:hover {
  color: var(--el-color-primary);
}
.help-tip__content {
  line-height: 1.6;
  font-size: 12px;
  white-space: pre-line;
}
</style>
