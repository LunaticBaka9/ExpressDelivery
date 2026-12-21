/**
 * 物流抽屉共享流程：选择运单、并行刷新详情和倒序轨迹，并丢弃过期响应。
 */

import { computed, ref } from 'vue'
import { useAsyncTask } from './use-async-task.js'

export function useWaybillTracking({ getDetail, getTracking }) {
  const visible = ref(false)
  const selected = ref(null)

  const task = useAsyncTask(async (waybillNo) => {
    const [waybill, trackingEvents] = await Promise.all([
      getDetail(waybillNo),
      getTracking(waybillNo),
    ])
    return {
      waybillNo,
      waybill,
      trackingEvents: Array.isArray(trackingEvents) ? trackingEvents : [],
    }
  })

  const waybill = computed(() => {
    const currentSelection = selected.value
    const result = task.data.value
    // 初始状态二者都为 null 时，不能因 undefined === undefined 而访问空结果。
    if (!result || !currentSelection?.waybillNo || result.waybillNo !== currentSelection.waybillNo) {
      return currentSelection ?? null
    }
    return result.waybill ?? currentSelection ?? null
  })
  const events = computed(() => {
    const result = task.data.value
    const waybillNo = selected.value?.waybillNo
    if (!result || !waybillNo || result.waybillNo !== waybillNo) return []
    return Array.isArray(result.trackingEvents) ? result.trackingEvents : []
  })

  function open(row) {
    if (!row?.waybillNo) return Promise.resolve({ ok: false })
    selected.value = row
    visible.value = true
    task.reset()
    return task.run(row.waybillNo)
  }

  function close() {
    visible.value = false
    task.reset()
    selected.value = null
  }

  function refresh() {
    if (!selected.value?.waybillNo) return Promise.resolve({ ok: false })
    return task.run(selected.value.waybillNo)
  }

  const drawerVisible = computed({
    get: () => visible.value,
    set: (value) => {
      if (value) visible.value = true
      else close()
    },
  })

  return {
    drawerVisible,
    selected,
    waybill,
    events,
    loading: task.loading,
    error: task.error,
    open,
    close,
    refresh,
  }
}
