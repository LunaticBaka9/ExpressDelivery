/**
 * 模块职责：由基础数据派生仪表盘统计指标（纯函数，无 UI/网络依赖）。
 *
 * 使用方式：
 *   import { summarizeDashboard } from '../domain/dashboard/dashboard-summary.js'
 *   const summary = computed(() => summarizeDashboard({ centers, merchants, products, users }))
 *
 * 说明：返回的指标只用于展示，不代表后端权威统计；便于单元测试与复用。
 */

const LOW_STOCK_THRESHOLD = 10

/** 安全统计数组长度 */
function count(list) {
    return Array.isArray(list) ? list.length : 0
}

/** 按谓词统计数量 */
function countBy(list, predicate) {
    return Array.isArray(list) ? list.filter(predicate).length : 0
}

/**
 * @param {{ centers?: object[], merchants?: object[], products?: object[], users?: object[] }} data
 */
export function summarizeDashboard({centers = [], merchants = [], products = [], users = []} = {}) {
    const activeCenters = countBy(centers, (item) => item.status === 1)
    const activeMerchants = countBy(merchants, (item) => item.status === 1)
    const vipMerchants = countBy(merchants, (item) => item.priorityLevel === 3)
    const onSaleProducts = countBy(products, (item) => item.status === 1)
    const lowStockProducts = products.filter(
        (item) => Number(item.stock ?? 0) < LOW_STOCK_THRESHOLD,
    )
    const totalStock = products.reduce((sum, item) => sum + Number(item.stock ?? 0), 0)
    const courierCount = countBy(users, (item) => item.role === 'COURIER')

    // 优先展示高优先级商家，便于运营关注
    const priorityMerchants = [...merchants]
        .sort((a, b) => Number(b.priorityLevel ?? 0) - Number(a.priorityLevel ?? 0))
        .slice(0, 6)

    return {
        centers: {total: count(centers), active: activeCenters},
        merchants: {total: count(merchants), active: activeMerchants, vip: vipMerchants},
        products: {
            total: count(products),
            onSale: onSaleProducts,
            lowStock: lowStockProducts.length,
            totalStock,
        },
        users: {total: count(users), couriers: courierCount},
        priorityMerchants,
        lowStockProducts: [...lowStockProducts]
            .sort((a, b) => Number(a.stock ?? 0) - Number(b.stock ?? 0))
            .slice(0, 6),
        lowStockThreshold: LOW_STOCK_THRESHOLD,
    }
}
