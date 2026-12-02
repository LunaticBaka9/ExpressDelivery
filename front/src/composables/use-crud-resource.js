/**
 * 模块职责：通用 CRUD 状态与流程（加载 / 新增 / 修改 / 删除），不包含任何 UI。
 *
 * 使用方式：
 *   const resource = useCrudResource(services.centers)
 *   await resource.load()
 *   const result = await resource.create({ name: '...' })
 *   if (result.ok) ElMessage.success('新增成功')   // 提示属于 UI 层职责
 *
 * 依赖注入：
 *   api 参数只需实现 { list, create, update, remove } 接口，
 *   因此可以注入真实 HTTP API，也可以在测试中注入内存假实现。
 *
 * 说明：
 *   - 每次写操作成功后自动重新拉取列表，保证前端与后端数据一致。
 *   - 错误保存在 error 中并随返回值透出，由调用方决定如何提示。
 */

import { ref } from 'vue'

/**
 * @param {{ list: Function, create: Function, update: Function, remove: Function }} api
 */
export function useCrudResource(api) {
  const items = ref([])
  const loading = ref(false)
  const saving = ref(false)
  const error = ref(null)

  /** 拉取列表；params 会被透传给 api.list */
  async function load(params = {}) {
    loading.value = true
    error.value = null
    try {
      const data = await api.list(params)
      items.value = Array.isArray(data) ? data : []
      return { ok: true, data: items.value }
    } catch (err) {
      error.value = err
      return { ok: false, error: err }
    } finally {
      loading.value = false
    }
  }

  /** 内部统一包装写操作：捕获异常并刷新列表 */
  async function mutate(task) {
    saving.value = true
    error.value = null
    try {
      const data = await task()
      await load()
      return { ok: true, data }
    } catch (err) {
      error.value = err
      return { ok: false, error: err }
    } finally {
      saving.value = false
    }
  }

  function create(payload) {
    return mutate(() => api.create(payload))
  }

  function update(id, payload) {
    return mutate(() => api.update(id, payload))
  }

  function remove(id) {
    return mutate(() => api.remove(id))
  }

  function clearError() {
    error.value = null
  }

  return { items, loading, saving, error, load, create, update, remove, clearError }
}
