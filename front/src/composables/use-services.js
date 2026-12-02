/**
 * 模块职责：在 Vue 组件中获取组合根注入的服务容器（依赖注入的消费端）。
 *
 * 使用方式：
 *   const services = useServices()
 *   services.centers.list()      // 数据访问
 *   services.plan.runPlan(req)   // 算法调用
 *
 * 约定：
 *   - 只能在 setup 作用域内调用（内部使用 inject）。
 *   - 若未在组合根中 provide，会直接抛出明确错误，避免出现“接口悄悄返回 undefined”的隐性耦合。
 */

import { inject } from 'vue'
import { SERVICES_KEY } from '../app/provide-keys.js'

export function useServices() {
  const services = inject(SERVICES_KEY, null)
  if (!services) {
    throw new Error(
      '服务容器未注入：请在 app/bootstrap.js 中通过 app.provide(SERVICES_KEY, services) 注入。',
    )
  }
  return services
}
