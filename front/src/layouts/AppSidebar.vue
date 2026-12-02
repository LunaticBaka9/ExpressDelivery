<!--
  模块职责：左侧导航栏——品牌区、路由菜单与版本信息，纯展示 + 导航事件上抛。
  使用方式：
    <AppSidebar :items="navigationItems" :active-path="route.path" :collapsed="collapsed"
                @navigate="path => router.push(path)" />
  说明：不直接依赖 router，导航动作由布局层统一处理，方便替换导航实现。
-->
<script setup>
import { Van } from '@element-plus/icons-vue'

defineProps({
  /** 导航条目 [{ path, title, icon }] */
  items: { type: Array, default: () => [] },
  /** 当前激活路径 */
  activePath: { type: String, default: '' },
  /** 是否折叠为图标模式 */
  collapsed: { type: Boolean, default: false },
})

const emit = defineEmits(['navigate'])
</script>

<template>
  <aside class="sidebar" :class="{ 'sidebar--collapsed': collapsed }">
    <div class="brand">
      <div class="brand__logo">
        <el-icon :size="22"><Van /></el-icon>
      </div>
      <div v-if="!collapsed" class="brand__text">
        <strong>快送智配</strong>
        <span>Express Delivery</span>
      </div>
    </div>

    <el-menu
      :default-active="activePath"
      :collapse="collapsed"
      :collapse-transition="false"
      class="sidebar__menu"
      @select="(index) => emit('navigate', index)"
    >
      <el-menu-item v-for="item in items" :key="item.path" :index="item.path">
        <el-icon><component :is="item.icon" /></el-icon>
        <template #title>{{ item.title }}</template>
      </el-menu-item>
    </el-menu>

    <div v-if="!collapsed" class="sidebar__footer">
      <span>课程设计 · 2026</span>
      <span>Vue 3 + Element Plus</span>
    </div>
  </aside>
</template>

<style scoped>
.sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 18px 12px;
  box-sizing: border-box;
  color: #dbe3f4;
  background: linear-gradient(180deg, #1b2440 0%, #141b30 60%, #101627 100%);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 6px 8px 22px;
  min-height: 48px;
}
.brand__logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  flex: none;
  border-radius: 12px;
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #8b5cf6);
  box-shadow: 0 8px 18px rgba(59, 130, 246, 0.35);
}
.brand__text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
  overflow: hidden;
  white-space: nowrap;
}
.brand__text strong {
  font-size: 17px;
  letter-spacing: 1px;
  color: #fff;
}
.brand__text span {
  font-size: 11px;
  color: #8fa0c4;
  letter-spacing: 0.6px;
}
.sidebar__menu {
  flex: 1;
  border-right: none;
  background: transparent;
  --el-menu-bg-color: transparent;
  --el-menu-text-color: #aab6d3;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.06);
  --el-menu-active-color: #ffffff;
}
.sidebar__menu :deep(.el-menu-item) {
  height: 46px;
  margin: 4px 0;
  border-radius: 10px;
  font-size: 14px;
}
.sidebar__menu :deep(.el-menu-item.is-active) {
  color: #fff;
  background: linear-gradient(90deg, rgba(59, 130, 246, 0.9), rgba(139, 92, 246, 0.75));
  box-shadow: 0 6px 16px rgba(59, 130, 246, 0.3);
}
.sidebar__menu :deep(.el-menu-item:hover) {
  color: #fff;
}
.sidebar--collapsed .brand {
  justify-content: center;
  padding-left: 0;
  padding-right: 0;
}
.sidebar--collapsed .sidebar__menu :deep(.el-menu-item) {
  justify-content: center;
  padding: 0 !important;
}
.sidebar__footer {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 14px 10px 4px;
  font-size: 11px;
  color: #6b7a9e;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}
</style>
