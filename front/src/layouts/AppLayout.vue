<!--
  模块职责：应用主布局——侧边栏 + 页头 + 路由内容区，并负责布局级交互状态与当前用户登出。
  使用方式：作为业务工作台嵌套路由的父级组件，由 Vue Router 渲染。
-->
<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, provide, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { LAYOUT_SCROLL_KEY } from '../app/provide-keys.js'
import { getNavigationItems } from '../app/routes.js'
import { useAuth } from '../composables/use-auth.js'
import AppSidebar from './AppSidebar.vue'
import AppHeader from './AppHeader.vue'

const route = useRoute()
const router = useRouter()
const { user, role, logout } = useAuth()

const manualCollapsed = ref(false)
const isNarrow = ref(false)
const mainRef = ref(null)

/** 内容区回到顶部（切换路由/页签时由布局统一处理） */
function scrollToTop() {
  nextTick(() => {
    const container = mainRef.value?.$el ?? mainRef.value
    container?.scrollTo?.({ top: 0, behavior: 'smooth' })
  })
}

provide(LAYOUT_SCROLL_KEY, scrollToTop)
watch(() => route.fullPath, scrollToTop)

const collapsed = computed(() => manualCollapsed.value || isNarrow.value)
const activePath = computed(() => route.path)
const visibleNavItems = computed(() => getNavigationItems(role.value))
const pageTitle = computed(() => route.meta?.title ?? '配送规划平台')
const pageSubtitle = computed(() => route.meta?.subtitle ?? '')
const breadcrumb = computed(() => {
  const titles = route.matched.map((item) => item.meta?.title).filter(Boolean)
  return titles.length ? ['首页', ...titles] : ['首页']
})

function handleResize() {
  isNarrow.value = window.innerWidth < 1100
}

function handleNavigate(path) {
  if (path !== route.path) router.push(path)
}

async function handleLogout() {
  await logout()
  ElMessage.success('已退出登录')
  router.replace({ name: 'login' })
}

onMounted(() => {
  handleResize()
  window.addEventListener('resize', handleResize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
})
</script>

<template>
  <div class="app-shell">
    <el-aside class="app-aside" :width="collapsed ? '76px' : '236px'">
      <AppSidebar
        :items="visibleNavItems"
        :active-path="activePath"
        :collapsed="collapsed"
        @navigate="handleNavigate"
      />
    </el-aside>

    <div class="app-body">
      <AppHeader
        :title="pageTitle"
        :subtitle="pageSubtitle"
        :breadcrumb="breadcrumb"
        :collapsed="collapsed"
        :user="user"
        @toggle="manualCollapsed = !manualCollapsed"
        @logout="handleLogout"
      />
      <el-main ref="mainRef" class="app-main">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--app-bg);
}
.app-aside {
  flex: none;
  transition: width 0.2s ease;
  background: #141b30;
}
.app-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}
.app-main {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px 32px;
}
@media (max-width: 900px) {
  .app-main {
    padding: 14px;
  }
}
</style>
