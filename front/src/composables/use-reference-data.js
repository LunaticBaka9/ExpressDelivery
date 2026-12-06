/**
 * 模块职责：加载配送规划所需的“基础参考数据”（配送中心、商家、商品、道路），供仪表盘与规划页复用。
 */

import { ref } from 'vue'

/**
 * @param {{ centersApi: object, merchantsApi: object, productsApi: object, roadsApi?: object }} apis
 */
export function useReferenceData({ centersApi, merchantsApi, productsApi, roadsApi }) {
  const centers = ref([])
  const merchants = ref([])
  const products = ref([])
  const roads = ref([])
  const loading = ref(false)
  const error = ref(null)
  const loaded = ref(false)

  /** 并行拉取基础数据（道路接口可选，加载失败时降级由前端生成稀疏路网） */
  async function load() {
    loading.value = true
    error.value = null
    try {
      const roadPromise = roadsApi ? roadsApi.list().catch(() => []) : Promise.resolve([])
      const [centerList, merchantList, productList, roadList] = await Promise.all([
        centersApi.list(),
        merchantsApi.list(),
        productsApi.list(),
        roadPromise,
      ])
      centers.value = Array.isArray(centerList) ? centerList : []
      merchants.value = Array.isArray(merchantList) ? merchantList : []
      products.value = Array.isArray(productList) ? productList : []
      roads.value = Array.isArray(roadList) ? roadList : []
      loaded.value = true
      return { ok: true }
    } catch (err) {
      error.value = err
      return { ok: false, error: err }
    } finally {
      loading.value = false
    }
  }

  return { centers, merchants, products, roads, loading, error, loaded, load }
}
