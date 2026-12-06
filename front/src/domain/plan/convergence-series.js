/**
 * 模块职责：把算法收敛历史（每代最优代价）转换为 SVG 折线图几何模型（纯函数）。
 *
 * 使用方式：
 *   const series = buildConvergenceSeries(result.convergenceHistory, { width: 680, height: 240 })
 *   series?.path / series?.areaPath / series?.yTicks 交给 <ConvergenceChart :series="series" />
 *
 * 说明：只计算坐标与刻度；颜色、字体、动画由图表组件负责。
 */

/**
 * @param {number[]} history 收敛历史（代价越小越好）
 * @param {{ width?: number, height?: number, padding?: { top: number, right: number, bottom: number, left: number } }} [options]
 */
export function buildConvergenceSeries(
    history,
    {width = 680, height = 240, padding = {top: 16, right: 18, bottom: 30, left: 52}} = {},
) {
    const values = (Array.isArray(history) ? history : [])
        .map((value) => Number(value))
        .filter((value) => Number.isFinite(value))

    if (values.length === 0) return null

    const {top, right, bottom, left} = padding
    const innerWidth = Math.max(1, width - left - right)
    const innerHeight = Math.max(1, height - top - bottom)

    let min = Math.min(...values)
    let max = Math.max(...values)
    if (max - min < 1e-6) {
        // 所有代代价相同：上下留出可视区间，避免折线贴边
        max += 1
        min -= 1
    }
    const span = max - min

    const points = values.map((value, index) => {
        const ratioX = values.length === 1 ? 0.5 : index / (values.length - 1)
        return {
            index,
            value,
            x: left + ratioX * innerWidth,
            y: top + (1 - (value - min) / span) * innerHeight,
        }
    })

    const path = points
        .map((point, index) => `${index === 0 ? 'M' : 'L'}${point.x.toFixed(2)},${point.y.toFixed(2)}`)
        .join(' ')

    const first = points[0]
    const last = points[points.length - 1]
    const baseline = top + innerHeight
    const areaPath = `${path} L ${last.x.toFixed(2)},${baseline.toFixed(2)} L ${first.x.toFixed(2)},${baseline.toFixed(2)} Z`

    // 5 条水平网格线与对应代价刻度（从低到高）
    const yTicks = Array.from({length: 5}, (_, index) => {
        const ratio = index / 4
        return {
            value: min + span * ratio,
            y: top + (1 - ratio) * innerHeight,
            label: (min + span * ratio).toFixed(1),
        }
    })

    return {
        width,
        height,
        points,
        path,
        areaPath,
        min,
        max,
        first: values[0],
        last: values[values.length - 1],
        generations: values.length,
        yTicks,
        axis: {
            left,
            right: width - right,
            top,
            bottom: baseline,
        },
    }
}
