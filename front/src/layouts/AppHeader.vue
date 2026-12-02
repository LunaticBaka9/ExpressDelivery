<!--
  模块职责：顶部页头——折叠按钮、面包屑、页面标题与右侧环境信息，纯展示 + 事件上抛。
  使用方式：
    <AppHeader :title="route.meta.title" :subtitle="route.meta.subtitle"
               :breadcrumb="breadcrumb" :collapsed="collapsed" @toggle="toggleSidebar" />
  说明：不依赖路由实例；所有数据由布局层通过 props 注入。
-->
<script setup>
import { Expand, Fold } from '@element-plus/icons-vue'

defineProps({
  /** 页面标题 */
  title: { type: String, default: '' },
  /** 页面副标题 */
  subtitle: { type: String, default: '' },
  /** 面包屑文本数组 */
  breadcrumb: { type: Array, default: () => [] },
  /** 侧边栏是否折叠（决定按钮图标） */
  collapsed: { type: Boolean, default: false },
})

const emit = defineEmits(['toggle'])
</script>

<template>
  <header class="app-header">
    <div class="app-header__left">
      <el-button text class="app-header__toggle" :title="collapsed ? '展开导航' : '收起导航'" @click="emit('toggle')">
        <el-icon :size="20">
          <Expand v-if="collapsed" />
          <Fold v-else />
        </el-icon>
      </el-button>

      <div class="app-header__titles">
        <el-breadcrumb separator="/" class="app-header__breadcrumb">
          <el-breadcrumb-item v-for="(item, index) in breadcrumb" :key="`${item}-${index}`">
            {{ item }}
          </el-breadcrumb-item>
        </el-breadcrumb>
        <div class="app-header__title-row">
          <h1>{{ title }}</h1>
          <p v-if="subtitle">{{ subtitle }}</p>
        </div>
      </div>
    </div>

    <div class="app-header__right">
      <el-tag type="info" effect="plain" round>本地开发环境</el-tag>
      <el-divider direction="vertical" />
      <el-avatar :size="34" class="app-header__avatar">管</el-avatar>
      <div class="app-header__user">
        <strong>管理员</strong>
        <span>系统管理员</span>
      </div>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 24px;
  background: rgba(255, 255, 255, 0.88);
  border-bottom: 1px solid var(--app-border);
  backdrop-filter: blur(10px);
}
.app-header__left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.app-header__toggle {
  padding: 8px;
  color: var(--app-text-secondary);
}
.app-header__titles {
  min-width: 0;
}
.app-header__breadcrumb {
  font-size: 12px;
  margin-bottom: 2px;
}
.app-header__title-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}
.app-header__title-row h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: var(--app-text-primary);
}
.app-header__title-row p {
  margin: 0;
  font-size: 12.5px;
  color: var(--app-text-tertiary);
}
.app-header__right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}
.app-header__avatar {
  background: linear-gradient(135deg, #3b82f6, #8b5cf6);
  color: #fff;
  font-size: 14px;
}
.app-header__user {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}
.app-header__user strong {
  font-size: 13px;
  color: var(--app-text-primary);
}
.app-header__user span {
  font-size: 11px;
  color: var(--app-text-tertiary);
}
@media (max-width: 900px) {
  .app-header__title-row p,
  .app-header__user,
  .app-header__right .el-divider {
    display: none;
  }
}
</style>
