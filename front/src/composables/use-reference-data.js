/**
 * 模块职责：加载配送规划所需的“基础参考数据”（配送中心、商家、商品），供仪表盘与规划页复用。
 *
 * 使用方式：
 *   const reference = useReferenceData({
 *     centersApi: services.centers,
 *     merchantsApi: services.merchants,
 *     productsApi: services.products,
 *   })
 *   await reference.load()
 *   reference.centers.value  // 列表数据
 *
 * 依赖注入：三个 API 适配器均由调用方传入，便于替换为假数据或分页实现。
 * 说明：本模块只做多请求并行聚合，不包含页面展示逻辑。
 */

import { ref } from 'vue'

/**
 * @param {{ centersApi: object, merchantsApi: object, productsApi: object }} apis
 */
export function useReferenceData({ centersApi, merchantsApi, productsApi }) {
  const centers = ref([])
  const merchants = ref([])
  const products = ref([])
  const loading = ref(false)
  const error = ref(null)
  const loaded = ref(false)

  /** 并行拉取三类基础数据 */
  async function load() {
    loading.value = true
    error.value = null
    try {
      const [centerList, merchantList, productList] = await Promise.all([
        centersApi.list(),
        merchantsApi.list(),
        productsApi.list(),
      ])
      centers.value = Array.isArray(centerList) ? centerList : []
      merchants.value = Array.isArray(merchantList) ? merchantList : []
      products.value = Array.isArray(productList) ? productList : []
      loaded.value = true
      return { ok: true }
    } catch (err) {
      error.value = err
      return { ok: false, error: err }
    } finally {
      loading.value = false
    }
  }

  return { centers, merchants, products, loading, error, loaded, load }
}
