/**
 * 模块职责：前端组合根（Composition Root）——装配认证存储、服务容器、History 路由与 Element Plus。
 *
 * 使用方式：
 *   bootstrapApp('#app')   // main.js 调用
 */

import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'

import App from '../App.vue'
import '../style.css'
import { appConfig } from '../config/app-config.js'
import { createAuthStore } from '../infra/auth-storage.js'
import { createAppServices } from '../services/service-container.js'
import { createAppRouter } from './create-app-router.js'
import { SERVICES_KEY } from './provide-keys.js'

/**
 * @param {string|Element} selector 挂载点
 * @param {{ config?: object, authStore?: object, services?: object, router?: object }} [options]
 * @returns {import('vue').App}
 */
export function bootstrapApp(selector = '#app', options = {}) {
  const config = options.config ?? appConfig
  const authStore = options.authStore ?? createAuthStore()
  let router = options.router ?? null

  const services =
    options.services ??
    createAppServices({
      config,
      authStore,
      onUnauthorized: () => {
        if (router && router.currentRoute.value.name !== 'login') {
          router.replace({
            name: 'login',
            query: { redirect: router.currentRoute.value.fullPath },
          })
        }
      },
    })

  if (!router) {
    router = createAppRouter({ authStore })
  }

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
