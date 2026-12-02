/**
 * 模块职责：组合根中的“服务容器”，把 HTTP 客户端与各资源 API 装配成可注入对象。
 *
 * 使用方式：
 *   const services = createAppServices({ config: appConfig })
 *   const { centers, merchants, products, users, plan } = services
 *
 * 依赖注入约定：
 *   - 可注入 http 客户端（测试时传入假实现），默认根据 config.api 创建真实 axios 客户端。
 *   - 页面/组件不直接 import axios 或 API 模块，而是通过 useServices() 从容器获取，
 *     从而做到“依赖通过参数/接口注入，避免硬编码耦合”。
 */

import { appConfig } from '../config/app-config.js'
import { createHttpClient } from '../infra/http-client.js'
import { createCenterApi } from '../api/center-api.js'
import { createMerchantApi } from '../api/merchant-api.js'
import { createProductApi } from '../api/product-api.js'
import { createUserApi } from '../api/user-api.js'
import { createPlanApi } from '../api/plan-api.js'

/**
 * @param {object} [options]
 * @param {typeof appConfig} [options.config] 运行期配置
 * @param {object} [options.http] 已创建的 HTTP 客户端（可选，用于测试/扩展）
 * @returns {{ config: object, http: object, centers: object, merchants: object, products: object, users: object, plan: object }}
 */
export function createAppServices({ config = appConfig, http } = {}) {
  const httpClient = http ?? createHttpClient(config.api)

  return {
    config,
    http: httpClient,
    centers: createCenterApi(httpClient),
    merchants: createMerchantApi(httpClient),
    products: createProductApi(httpClient),
    users: createUserApi(httpClient),
    plan: createPlanApi(httpClient),
  }
}
