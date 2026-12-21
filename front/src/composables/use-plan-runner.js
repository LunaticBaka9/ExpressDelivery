/**
 * 模块职责：配送规划与路线动态调整的运行编排——场景校验 -> 请求接口 -> 归一化结果。
 */

import { computed, ref, shallowRef } from 'vue'
import { buildPlanRequest, buildRouteAdjustRequest } from '../domain/plan/plan-request.js'
import { validateScenario } from '../domain/plan/plan-validator.js'
import { normalizePlanResult } from '../domain/plan/plan-result.js'
import { summarizePlanResult } from '../domain/plan/plan-summary.js'

/**
 * @param {{ planApi: { runPlan: Function, adjustRoute?: Function } }} options
 */
export function usePlanRunner({ planApi }) {
  const result = shallowRef(null)
  const loading = ref(false)
  const adjusting = ref(false)
  const error = ref(null)
  const validationErrors = ref([])
  const warnings = ref([])
  const lastRunAt = ref(null)

  const summary = computed(() => summarizePlanResult(result.value))

  async function run(scenario) {
    validationErrors.value = []
    warnings.value = []
    error.value = null

    const validation = validateScenario(scenario)
    warnings.value = validation.warnings

    if (!validation.valid) {
      validationErrors.value = validation.errors
      return { ok: false, validationErrors: validation.errors, warnings: validation.warnings }
    }

    loading.value = true
    try {
      const raw = await planApi.runPlan(buildPlanRequest(scenario))
      const normalized = normalizePlanResult(raw)
      result.value = normalized
      lastRunAt.value = new Date()
      return { ok: true, data: normalized, warnings: validation.warnings }
    } catch (err) {
      error.value = err
      return { ok: false, error: err, warnings: validation.warnings }
    } finally {
      loading.value = false
    }
  }

  /**
   * 对当前规划结果中的某辆车执行局部动态调整（临时插单、撤单、上下调序、互换）并实时重算。
   */
  async function adjustRoute(scenario, { targetVehicleId, operation, siteNo, anchorSiteNo = null } = {}) {
    if (!result.value || !planApi?.adjustRoute) {
      return { ok: false, error: new Error('尚未生成可调整的配送路线') }
    }
    adjusting.value = true
    error.value = null
    try {
      const payload = buildRouteAdjustRequest({
        scenario,
        routes: result.value.routes,
        targetVehicleId,
        operation,
        siteNo,
        anchorSiteNo,
      })
      const raw = await planApi.adjustRoute(payload)
      const normalized = normalizePlanResult(raw)
      // 保留原有优化过程曲线便于继续查看对照，同时更新最新路线、里程与规则校验
      if (result.value.convergenceHistory?.length > 1 && normalized.convergenceHistory.length <= 1) {
        normalized.convergenceHistory = [...result.value.convergenceHistory]
      }
      result.value = normalized
      lastRunAt.value = new Date()
      return { ok: true, data: normalized }
    } catch (err) {
      error.value = err
      return { ok: false, error: err }
    } finally {
      adjusting.value = false
    }
  }

  function clear() {
    result.value = null
    error.value = null
    validationErrors.value = []
    warnings.value = []
    lastRunAt.value = null
  }

  return {
    result,
    loading,
    adjusting,
    error,
    validationErrors,
    warnings,
    lastRunAt,
    summary,
    run,
    adjustRoute,
    clear,
  }
}
