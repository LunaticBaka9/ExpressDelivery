/**
 * 模块职责：表格数据的纯函数工具——关键字过滤、条件过滤、分页切片。
 *
 * 使用方式：
 *   const filtered = filterRowsByKeyword(rows, '北京', ['name', 'address'])
 *   const matched = filterRowsByFilters(filtered, schema.filters, { status: 1 })
 *   const page = paginateRows(matched, 1, 10)
 *
 * 说明：与 Vue 无关，方便独立验证；不修改入参数组。
 */

/**
 * 按关键字模糊匹配指定字段（大小写不敏感）。
 * @param {object[]} rows 原始行
 * @param {string} keyword 关键字
 * @param {string[]} [keys] 参与匹配的字段
 */
export function filterRowsByKeyword(rows, keyword, keys = []) {
    const text = String(keyword ?? '').trim().toLowerCase()
    if (!text || keys.length === 0) return rows
    return rows.filter((row) =>
        keys.some((key) => String(row?.[key] ?? '').toLowerCase().includes(text)),
    )
}

/**
 * 按筛选器定义过滤行；筛选器值未选择（null/''）时不生效。
 * @param {object[]} rows
 * @param {Array<{ prop: string }>} filters 筛选器定义
 * @param {Record<string, unknown>} activeValues 当前筛选值
 */
export function filterRowsByFilters(rows, filters = [], activeValues = {}) {
    const active = filters.filter(({prop}) => {
        const value = activeValues[prop]
        return value !== null && value !== undefined && value !== ''
    })
    if (active.length === 0) return rows
    return rows.filter((row) =>
        active.every(({prop}) => row?.[prop] === activeValues[prop]),
    )
}

/**
 * 本地分页切片，返回当前页数据与分页元信息。
 * @param {object[]} rows 已过滤的行
 * @param {number} page 1 起始页码
 * @param {number} pageSize 每页条数
 */
export function paginateRows(rows, page, pageSize) {
    const total = rows.length
    const size = Math.max(1, Number(pageSize) || 10)
    const maxPage = Math.max(1, Math.ceil(total / size))
    const current = Math.min(Math.max(1, Number(page) || 1), maxPage)
    const start = (current - 1) * size
    return {
        rows: rows.slice(start, start + size),
        total,
        current,
        pageSize: size,
        maxPage,
    }
}
