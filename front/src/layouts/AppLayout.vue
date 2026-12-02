<!--
  模块职责：应用主布局——侧边栏 + 页头 + 路由内容区，并负责布局级交互状态（折叠、响应式）。
  使用方式：
    <AppLayout /> 由 App.vue 渲染；内部通过 router-view 承载各页面。
  说明：
    - 布局只处理“结构与布局状态”，页面内容与业务逻辑在 views/components 中；
    - 路由标题/面包屑从 route.meta 派生，避免页面重复声明。
-->
<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, provide, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { LAYOUT_SCROLL_KEY } from '../app/provide-keys.js'
import { navigationItems } from '../app/routes.js'
import AppSidebar from './AppSidebar.vue'
import AppHeader from './AppHeader.vue'

const route = useRoute()
const router = useRouter()

const manualCollapsed = ref(false)
const isNarrow = ref(false)
const mainRef = ref(null)

/** 内容区回到顶部（切换路由/页签时由布局统一处理） */
function scrollToTop() {
  nextTick(() => {
    // el-main 的 ref 是组件实例，需要取 $el 得到真实滚动容器
    const container = mainRef.value?.$el ?? mainRef.value
    container?.scrollTo?.({ top: 0, behavior: 'smooth' })
  })
}

// 向页面提供滚动控制器，避免页面直接操作布局 DOM
provide(LAYOUT_SCROLL_KEY, scrollToTop)

// 路由切换后回到内容顶部
watch(() => route.fullPath, scrollToTop)

/** 窄屏自动折叠，桌面端由用户手动控制 */
const collapsed = computed(() => manualCollapsed.value || isNarrow.value)
const activePath = computed(() => route.path)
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
        :items="navigationItems"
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
        @toggle="manualCollapsed = !manualCollapsed"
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
