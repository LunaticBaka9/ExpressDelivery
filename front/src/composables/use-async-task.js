/**
 * 模块职责：通用的“异步任务状态机”——统一维护 loading / error / data 与并发竞态。
 *
 * 使用方式：
 *   const searchTask = useAsyncTask((request) => planApi.searchPath(request))
 *   const { ok, data, error } = await searchTask.run(searchRequest)
 *
 * 设计说明：
 *   - 任务执行函数通过参数注入，本模块不知道请求细节，只负责状态流转。
 *   - 使用自增 requestId 丢弃过期响应，避免快速点击时旧结果覆盖新结果。
 *   - 不弹消息、不写 console，提示信息由 UI 层决定。
 */

import {ref, shallowRef} from 'vue'

/**
 * @param {(...args: any[]) => Promise<any>} taskExecutor 实际执行异步任务的函数
 * @param {{ initialData?: any }} [options]
 */
export function useAsyncTask(taskExecutor, {initialData = null} = {}) {
    const data = shallowRef(initialData)
    const loading = ref(false)
    const error = ref(null)
    let requestId = 0

    /**
     * 执行任务。
     * @returns {Promise<{ ok: true, data: any } | { ok: false, error: Error }>}
     */
    async function run(...args) {
        const currentId = ++requestId
        loading.value = true
        error.value = null
        try {
            const result = await taskExecutor(...args)
            if (currentId === requestId) {
                data.value = result
            }
            return {ok: true, data: result}
        } catch (err) {
            if (currentId === requestId) {
                error.value = err
            }
            return {ok: false, error: err}
        } finally {
            if (currentId === requestId) {
                loading.value = false
            }
        }
    }

    /** 清空状态（例如切换场景时重置结果） */
    function reset() {
        requestId += 1
        data.value = initialData
        error.value = null
        loading.value = false
    }

    return {data, loading, error, run, reset}
}
