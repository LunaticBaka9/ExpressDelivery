/**
 * 模块职责：路由表与侧边导航数据的唯一来源。
 *
 * 使用方式：
 *   - 路由：createAppRouter() 读取 routes 创建 router；
 *   - 导航：布局层读取 navigationItems 渲染侧边栏。
 *
 * 说明：
 *   - 所有页面组件使用懒加载，降低首屏体积；
 *   - meta.nav = true 的路由才会出现在侧边导航中；
 *   - meta.title / meta.subtitle 同时用于页头面包屑与描述。
 */

export const routes = [
    {
        path: '/',
        redirect: '/dashboard',
    },
    {
        path: '/dashboard',
        name: 'dashboard',
        component: () => import('../views/DashboardView.vue'),
        meta: {
            title: '运营概览',
            subtitle: '配送网络基础数据、库存预警与系统能力总览',
            icon: 'DataAnalysis',
            nav: true,
        },
    },
    {
        path: '/plan',
        name: 'plan',
        component: () => import('../views/PlanView.vue'),
        meta: {
            title: '配送规划',
            subtitle: '构建场景，运行路径搜索、智能优化、规则校验与拥堵预测',
            icon: 'Guide',
            nav: true,
        },
    },
    {
        path: '/centers',
        name: 'centers',
        component: () => import('../views/CenterView.vue'),
        meta: {
            title: '配送中心',
            subtitle: '维护中心坐标、仓储容量与运力参数',
            icon: 'OfficeBuilding',
            nav: true,
        },
    },
    {
        path: '/merchants',
        name: 'merchants',
        component: () => import('../views/MerchantView.vue'),
        meta: {
            title: '商家管理',
            subtitle: '维护配送点坐标、优先级与营业时间',
            icon: 'Shop',
            nav: true,
        },
    },
    {
        path: '/products',
        name: 'products',
        component: () => import('../views/ProductView.vue'),
        meta: {
            title: '商品管理',
            subtitle: '维护商品分类、重量、体积与库存',
            icon: 'Goods',
            nav: true,
        },
    },
    {
        path: '/users',
        name: 'users',
        component: () => import('../views/UserView.vue'),
        meta: {
            title: '用户管理',
            subtitle: '维护管理员、顾客、配送员与商家账号',
            icon: 'User',
            nav: true,
        },
    },
    {
        path: '/:pathMatch(.*)*',
        name: 'not-found',
        component: () => import('../views/NotFoundView.vue'),
        meta: {title: '页面不存在'},
    },
]

/** 侧边导航条目（由路由表派生，避免两处维护） */
export const navigationItems = routes
    .filter((route) => route.meta?.nav)
    .map((route) => ({
        path: route.path,
        title: route.meta.title,
        icon: route.meta.icon,
    }))
