/**
 * 模块职责：配送规划的运行编排——场景校验 -> 构建请求 -> 调用算法接口 -> 归一化结果。
 *
 * 使用方式：
 *   const runner = usePlanRunner({ planApi: services.plan })
 *   const res = await runner.run(scenario.scenarioInput.value)
 *   if (res.ok) { ... } else if (res.validationErrors.length) { ... }
 *
 * 依赖注入：planApi 由调用方传入（只需实现 runPlan 方法），便于测试替换。
 * 说明：本模块不弹消息、不切换页签，交互提示由页面决定。
 */

import { computed, ref, shallowRef } from 'vue'
import { buildPlanRequest } from '../domain/plan/plan-request.js'
import { validateScenario } from '../domain/plan/plan-validator.js'
import { normalizePlanResult } from '../domain/plan/plan-result.js'
import { summarizePlanResult } from '../domain/plan/plan-summary.js'

/**
 * @param {{ planApi: { runPlan: Function } }} options
 */
export function usePlanRunner({ planApi }) {
  const result = shallowRef(null)
  const loading = ref(false)
  const error = ref(null)
  const validationErrors = ref([])
  const warnings = ref([])
  const lastRunAt = ref(null)

  /** KPI 汇总（供页面直接展示） */
  const summary = computed(() => summarizePlanResult(result.value))

  /**
   * 运行配送规划。
   * @param {object} scenario 场景编辑器输出的 scenarioInput
   * @returns {Promise<{ ok: boolean, data?: object, error?: Error, validationErrors?: string[], warnings?: string[] }>}
   */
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

  /** 清空规划结果与提示 */
  function clear() {
    result.value = null
    error.value = null
    validationErrors.value = []
    warnings.value = []
    lastRunAt.value = null
  }

  return { result, loading, error, validationErrors, warnings, lastRunAt, summary, run, clear }
}
