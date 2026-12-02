/**
 * 模块职责：集中声明 Vue provide/inject 使用的注入键（Symbol），避免字符串键冲突。
 *
 * 使用方式：
 *   // 组合根
 *   app.provide(SERVICES_KEY, services)
 *   // 任意后代组件
 *   const services = useServices()
 *
 * 说明：本模块只有常量，没有逻辑与副作用。
 */

/** 服务容器注入键：值为 createAppServices() 返回的对象 */
export const SERVICES_KEY = Symbol('express-delivery:services')

/** 布局滚动控制器注入键：值为 () => void，用于切页/切页签后回到顶部 */
export const LAYOUT_SCROLL_KEY = Symbol('express-delivery:layout-scroll')
