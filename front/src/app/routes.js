/**
 * 模块职责：基于 Vue Router 嵌套路由构建组件模块（认证模块 + 业务工作台模块）与导航元数据。
 *
 * 使用方式：
 *   - 路由：createAppRouter() 读取 routes 创建 router（History 模式）；
 *   - 导航：布局层调用 getNavigationItems(role) 派生当前角色可见的侧边导航。
 */

import AppLayout from '../layouts/AppLayout.vue'
import AuthLayout from '../layouts/AuthLayout.vue'

export const routes = [
  {
    path: '/auth',
    component: AuthLayout,
    redirect: '/login',
    meta: { guestOnly: true },
    children: [
      {
        path: '/login',
        name: 'login',
        component: () => import('../views/LoginView.vue'),
        meta: {
          title: '用户登录',
          guestOnly: true,
        },
      },
      {
        path: '/register',
        name: 'register',
        component: () => import('../views/RegisterView.vue'),
        meta: {
          title: '用户注册',
          guestOnly: true,
        },
      },
    ],
  },
  {
    path: '/',
    component: AppLayout,
    meta: { requiresAuth: true },
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('../views/DashboardView.vue'),
        meta: {
          title: '运营概览',
          subtitle: '配送网络基础数据、库存预警与日常调度总览',
          icon: 'DataAnalysis',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN', 'MERCHANT', 'COURIER'],
        },
      },
      {
        path: 'my-parcels',
        name: 'my-parcels',
        component: () => import('../views/MyParcelsView.vue'),
        meta: {
          title: '我的包裹',
          subtitle: '查询本人包裹的配送状态、最近站点与完整物流轨迹',
          icon: 'Box',
          nav: true,
          requiresAuth: true,
          roles: ['CUSTOMER'],
        },
      },
      {
        path: 'data-structures',
        name: 'data-structure-analysis',
        component: () => import('../views/DataStructureAnalysisView.vue'),
        meta: {
          title: '数据结构分析',
          subtitle: '基于真实业务对象观察图、哈希表、双向链表、栈与队列',
          icon: 'Share',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN'],
        },
      },
      {
        path: 'algorithms',
        name: 'algorithm-analysis',
        component: () => import('../views/AlgorithmAnalysisView.vue'),
        meta: {
          title: '算法设计分析',
          subtitle: '回放最短路径搜索与配送优化过程，对比同一场景下的求解结果',
          icon: 'DataAnalysis',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN'],
        },
      },
      {
        path: 'waybills',
        name: 'waybills',
        component: () => import('../views/WaybillManagementView.vue'),
        meta: {
          title: '运单管理',
          subtitle: '创建运单、分配配送员并登记发货、到站、派送与签收状态',
          icon: 'Tickets',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN', 'MERCHANT', 'COURIER'],
        },
      },
      {
        path: 'plan',
        name: 'plan',
        component: () => import('../views/PlanView.vue'),
        meta: {
          title: '配送规划',
          subtitle: '配置配送站点、车辆与路网条件，查询可达路径并生成配送方案',
          icon: 'Guide',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN', 'COURIER'],
        },
      },
      {
        path: 'roads',
        name: 'road-management',
        component: () => import('../views/RoadManagementView.vue'),
        meta: {
          title: '道路管理',
          subtitle: '维护正式道路通车状态并撤销最近一次状态变更',
          icon: 'Connection',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN'],
        },
      },
      {
        path: 'centers',
        name: 'centers',
        component: () => import('../views/CenterView.vue'),
        meta: {
          title: '配送中心',
          subtitle: '维护中心坐标、仓储容量与运力参数',
          icon: 'OfficeBuilding',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN'],
        },
      },
      {
        path: 'merchants',
        name: 'merchants',
        component: () => import('../views/MerchantView.vue'),
        meta: {
          title: '商家管理',
          subtitle: '维护配送点坐标、优先级与营业时间',
          icon: 'Shop',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN', 'MERCHANT'],
        },
      },
      {
        path: 'products',
        name: 'products',
        component: () => import('../views/ProductView.vue'),
        meta: {
          title: '商品管理',
          subtitle: '维护商品分类、重量、体积与库存',
          icon: 'Goods',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN', 'MERCHANT'],
        },
      },
      {
        path: 'users',
        name: 'users',
        component: () => import('../views/UserView.vue'),
        meta: {
          title: '用户管理',
          subtitle: '维护管理员、顾客、配送员与商家账号',
          icon: 'User',
          nav: true,
          requiresAuth: true,
          roles: ['ADMIN'],
        },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('../views/NotFoundView.vue'),
        meta: {
          title: '页面不存在',
          requiresAuth: true,
        },
      },
    ],
  },
]

const workspaceRoute = routes.find((route) => route.path === '/')
const workspaceChildren = workspaceRoute?.children ?? []

/** 全部侧边导航条目（兼容历史导出） */
export const navigationItems = workspaceChildren
  .filter((route) => route.meta?.nav)
  .map((route) => ({
    path: `/${route.path}`,
    title: route.meta.title,
    icon: route.meta.icon,
    roles: route.meta.roles ?? null,
  }))

/** 按用户角色过滤侧边导航条目 */
export function getNavigationItems(role) {
  return navigationItems.filter((item) => !item.roles || (role && item.roles.includes(role)))
}

const STAFF_ROLES = ['ADMIN', 'MERCHANT', 'COURIER']

export function isSupportedRole(role) {
  return role === 'CUSTOMER' || STAFF_ROLES.includes(role)
}

/** 所有角色落地页统一从这里派生，避免登录、守卫和根路由各写一套规则。 */
export function getRoleHomePath(role) {
  if (role === 'CUSTOMER') return '/my-parcels'
  if (STAFF_ROLES.includes(role)) return '/dashboard'
  return '/login'
}

/** 对 router.resolve() 结果的完整 matched 链校验角色。 */
export function isRouteAllowedForRole(route, role) {
  return (route?.matched ?? []).every((record) => {
    const roles = record.meta?.roles
    return !Array.isArray(roles) || roles.length === 0 || roles.includes(role)
  })
}
