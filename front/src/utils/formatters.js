/**
 * 模块职责：纯展示格式化工具（数字、距离、时长、时间、坐标）。
 *
 * 使用方式：
 *   import { formatDistance, formatDuration } from '../utils/formatters.js'
 *   formatDistance(12.345)   // '12.35 km'
 *   formatDuration(95)       // '1 小时 35 分'
 *
 * 说明：本模块无副作用、不依赖 Vue，可被组件与领域层复用。
 *      只负责“值 -> 可读文本”，不承担业务判断。
 */

/** 数值保留指定位数；非法值显示占位符 */
export function formatNumber(value, digits = 2, placeholder = '-') {
    const num = Number(value)
    if (!Number.isFinite(num)) return placeholder
    return num.toFixed(digits)
}

/** 距离（公里）格式化 */
export function formatDistance(km) {
    return `${formatNumber(km, 2)} km`
}

/** 分钟数格式化为“X 小时 Y 分钟” */
export function formatDuration(minutes) {
    const total = Number(minutes)
    if (!Number.isFinite(total)) return '-'
    const rounded = Math.round(total)
    const hours = Math.floor(rounded / 60)
    const mins = rounded % 60
    if (hours <= 0) return `${mins} 分钟`
    if (mins === 0) return `${hours} 小时`
    return `${hours} 小时 ${mins} 分`
}

/** 分钟数格式化为 HH:mm 时钟文本（0 -> 00:00） */
export function formatClock(minutes) {
    const total = Number(minutes)
    if (!Number.isFinite(total)) return '-'
    const normalized = ((Math.round(total) % 1440) + 1440) % 1440
    const hours = String(Math.floor(normalized / 60)).padStart(2, '0')
    const mins = String(normalized % 60).padStart(2, '0')
    return `${hours}:${mins}`
}

/** 后端 LocalDateTime 字符串（2026-12-02T17:32:00）转为本地可读时间 */
export function formatDateTime(value) {
    if (!value) return '-'
    const date = new Date(value)
    if (Number.isNaN(date.getTime())) return String(value)
    const pad = (n) => String(n).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
        date.getHours(),
    )}:${pad(date.getMinutes())}`
}

/** 平面坐标格式化为 (x, y)，用于表格展示 */
export function formatCoordinate(x, y) {
    const px = Number.isFinite(Number(x)) ? formatNumber(x, 1) : '-'
    const py = Number.isFinite(Number(y)) ? formatNumber(y, 1) : '-'
    return `(${px}, ${py})`
}
