/**
 * 运单列表共享状态：真实异步加载、关键字/状态/优先级筛选与本地分页。
 */

import { computed, ref, watch } from 'vue'
import { appConfig } from '../config/app-config.js'
import { filterWaybills } from '../features/waybill/waybill-meta.js'
import { paginateRows } from '../utils/row-utils.js'
import { useAsyncTask } from './use-async-task.js'

export function useWaybillList(fetcher) {
  const {
    data: items,
    loading,
    error,
    run: load,
  } = useAsyncTask(fetcher, { initialData: [] })

  const keyword = ref('')
  const statusFilter = ref('')
  const priorityFilter = ref('')
  const page = ref(1)
  const pageSize = ref(appConfig.table.pageSize)

  const filteredItems = computed(() => filterWaybills(items.value, {
    keyword: keyword.value,
    status: statusFilter.value,
    priority: priorityFilter.value,
  }))
  const pagination = computed(() => paginateRows(filteredItems.value, page.value, pageSize.value))
  const hasFilters = computed(() => Boolean(
    keyword.value.trim() || statusFilter.value || priorityFilter.value !== '',
  ))

  watch([keyword, statusFilter, priorityFilter, pageSize], () => {
    page.value = 1
  })
  watch(() => pagination.value.maxPage, (maxPage) => {
    if (page.value > maxPage) page.value = maxPage
  })

  return {
    items,
    loading,
    error,
    load,
    keyword,
    statusFilter,
    priorityFilter,
    page,
    pageSize,
    filteredItems,
    pagination,
    hasFilters,
  }
}
