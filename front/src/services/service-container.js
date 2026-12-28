/**
 * 模块职责：组合根中的“服务容器”，把认证存储、HTTP 客户端与各资源 API 装配成可注入对象。
 *
 * 使用方式：
 *   const services = createAppServices({ config: appConfig, onUnauthorized })
 *   const { auth, authStore, centers, merchants, products, users, plan } = services
 */

import { appConfig } from '../config/app-config.js'
import { createAuthStore } from '../infra/auth-storage.js'
import { createHttpClient } from '../infra/http-client.js'
import { createAuthApi } from '../api/auth-api.js'
import { createCenterApi } from '../api/center-api.js'
import { createMerchantApi } from '../api/merchant-api.js'
import { createProductApi } from '../api/product-api.js'
import { createRoadApi } from '../api/road-api.js'
import { createUserApi } from '../api/user-api.js'
import { createPlanApi } from '../api/plan-api.js'
import { createDataTransferApi } from '../api/data-transfer-api.js'
import { createWaybillApi } from '../api/waybill-api.js'

/**
 * @param {object} [options]
 * @param {typeof appConfig} [options.config] 运行期配置
 * @param {object} [options.authStore] 认证会话存储实例
 * @param {Function} [options.onUnauthorized] 401 未登录处理回调
 * @param {object} [options.http] 已创建的 HTTP 客户端（可选，用于测试/扩展）
 */
export function createAppServices({
  config = appConfig,
  authStore = createAuthStore(),
  onUnauthorized,
  http,
} = {}) {
  const httpClient =
    http ??
    createHttpClient({
      ...config.api,
      getToken: () => authStore.getToken(),
      onUnauthorized: (error) => {
        authStore.clearSession()
        onUnauthorized?.(error)
      },
    })

  return {
    config,
    authStore,
    http: httpClient,
    auth: createAuthApi(httpClient),
    centers: createCenterApi(httpClient),
    merchants: createMerchantApi(httpClient),
    products: createProductApi(httpClient),
    roads: createRoadApi(httpClient),
    users: createUserApi(httpClient),
    plan: createPlanApi(httpClient, () => authStore.getToken()),
    dataTransfer: createDataTransferApi(httpClient),
    waybills: createWaybillApi(httpClient),
  }
}
