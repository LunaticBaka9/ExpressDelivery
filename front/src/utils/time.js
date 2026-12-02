/**
 * 模块职责：时间字符串与“当日分钟数”之间的纯转换工具。
 *
 * 使用方式：
 *   parseClock('08:30')              // 510
 *   parseBusinessHours('08:00-21:00')// { start: 480, end: 1260 }
 *   formatClock(510)                 // '08:30'
 *
 * 背景：算法服务的时间窗字段 earliest_minute / latest_minute 使用“当日分钟数”，
 *      而数据库中的营业时间使用 'HH:mm' 字符串，因此需要集中在边界处转换。
 *
 * 说明：无副作用；非法输入回退到安全默认值，避免生成 NaN 导致算法请求失败。
 */

/** 将 'HH:mm' 解析为当日分钟数；非法返回 null */
export function parseClock(text) {
    if (typeof text !== 'string') return null
    const matched = text.trim().match(/^(\d{1,2}):(\d{2})$/)
    if (!matched) return null
    const hours = Number(matched[1])
    const minutes = Number(matched[2])
    if (hours > 23 || minutes > 59) return null
    return hours * 60 + minutes
}

/**
 * 解析营业时间段，例如 '08:00-21:00'。
 * @param {string} [range] 营业时间文本
 * @param {{ start?: number, end?: number }} [fallback] 解析失败时的回退值
 */
export function parseBusinessHours(range, fallback = {start: 0, end: 1440}) {
    if (typeof range !== 'string') return {...fallback}
    const [startText, endText] = range.split('-').map((part) => part?.trim())
    const start = parseClock(startText)
    const end = parseClock(endText)
    return {
        start: start ?? fallback.start,
        end: end ?? fallback.end,
    }
}

/** 将当日分钟数格式化为 'HH:mm'（超过 24 点按取模处理） */
export function formatClock(minutes) {
    const total = Number(minutes)
    if (!Number.isFinite(total)) return '00:00'
    const normalized = ((Math.round(total) % 1440) + 1440) % 1440
    return `${String(Math.floor(normalized / 60)).padStart(2, '0')}:${String(
        normalized % 60,
    ).padStart(2, '0')}`
}
