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
    redirect: '/dashboard',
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
