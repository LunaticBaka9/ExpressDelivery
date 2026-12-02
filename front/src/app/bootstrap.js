/**
 * 模块职责：前端组合根（Composition Root）——装配服务容器、路由、Element Plus 与全局图标。
 *
 * 使用方式：
 *   bootstrapApp('#app')   // main.js 调用
 *
 * 依赖注入：
 *   - 服务容器（HTTP + 各资源 API）通过 app.provide(SERVICES_KEY, services) 注入；
 *   - 路由历史模式、配置均可通过参数替换，便于测试与多环境部署；
 *   - 组件内部禁止 import axios/API 模块，只能通过 useServices() 获取。
 *
 * 说明：这是唯一允许同时依赖“基础设施 + UI 框架”的装配文件，不承载业务逻辑。
 */

import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'

import App from '../App.vue'
import '../style.css'
import { appConfig } from '../config/app-config.js'
import { createAppServices } from '../services/service-container.js'
import { createAppRouter } from './create-app-router.js'
import { SERVICES_KEY } from './provide-keys.js'

/**
 * @param {string|Element} selector 挂载点
 * @param {{ config?: object, services?: object, router?: object }} [options] 可替换依赖
 * @returns {import('vue').App}
 */
export function bootstrapApp(selector = '#app', options = {}) {
  const config = options.config ?? appConfig
  const services = options.services ?? createAppServices({ config })
  const router = options.router ?? createAppRouter()

  const app = createApp(App)

  // 依赖注入：所有页面/组件通过 useServices() 获取，而不是直接 import API 模块
  app.provide(SERVICES_KEY, services)

  // 全局注册 Element Plus 图标，便于 <component :is="'Shop'" /> 使用
  for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
    app.component(name, component)
  }

  app.use(router)
  app.use(ElementPlus, { locale: zhCn })
  app.mount(selector)

  return app
}
