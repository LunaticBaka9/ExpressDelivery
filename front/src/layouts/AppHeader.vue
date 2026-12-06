<!--
  模块职责：顶部页头——折叠按钮、面包屑、页面标题与当前登录用户信息、退出登录操作。
  使用方式：由 AppLayout 通过 props 传入数据并监听 toggle / logout 事件。
-->
<script setup>
import { computed } from 'vue'
import { Expand, Fold, SwitchButton } from '@element-plus/icons-vue'
import { ROLE_TAG_MAP } from '../features/shared/enums.js'

const props = defineProps({
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  breadcrumb: { type: Array, default: () => [] },
  collapsed: { type: Boolean, default: false },
  user: { type: Object, default: null },
})

const emit = defineEmits(['toggle', 'logout'])

const displayName = computed(() => props.user?.username || '未登录')
const roleInfo = computed(() => {
  const code = props.user?.role
  return ROLE_TAG_MAP[code] ?? { text: code || '访客', type: 'info' }
})
const avatarText = computed(() => displayName.value.slice(0, 1).toUpperCase())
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
      <el-tag :type="roleInfo.type" effect="plain">{{ roleInfo.text }}</el-tag>
      <el-divider direction="vertical" />
      <el-avatar :size="34" shape="square" class="app-header__avatar">{{ avatarText }}</el-avatar>
      <div class="app-header__user">
        <strong>{{ displayName }}</strong>
        <span>{{ user?.phone || roleInfo.text }}</span>
      </div>
      <el-button plain type="danger" size="small" :icon="SwitchButton" @click="emit('logout')">
        退出
      </el-button>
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
  background: rgba(255, 255, 255, 0.94);
  border-bottom: 1px solid var(--app-border);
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
  background: #2563eb;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  border-radius: 0;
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
