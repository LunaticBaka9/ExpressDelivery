/**
 * 模块职责：前端运行期配置的唯一定义处（后端地址、超时、算法默认参数、分页大小）。
 *
 * 使用方式：
 *   import { appConfig } from '../config/app-config.js'
 *   const services = createAppServices({ config: appConfig })
 *
 * 依赖注入约定：
 *   - 本模块只读取 Vite 注入的环境变量，不发起任何请求、不包含业务逻辑。
 *   - 组件禁止直接读取 import.meta.env，统一由组合根（bootstrap）读取本配置后向下注入。
 */

const env = import.meta.env ?? {}

/** 将字符串环境变量安全地转为数字，非法值回退到默认值 */
function toNumber(value, fallback) {
    const parsed = Number(value)
    return Number.isFinite(parsed) ? parsed : fallback
}

export const appConfig = Object.freeze({
    /** HTTP 基础设施配置：开发环境经 Vite 代理访问 Spring Boot 后端 */
    api: {
        baseURL: env.VITE_API_BASE_URL || '/api',
        timeout: toNumber(env.VITE_API_TIMEOUT, 15000),
    },
    /** 配送规划表单的初始默认值（仅作为 UI 初值，真正约束由算法服务校验） */
    planDefaults: {
        algorithm: 'GA',
        gaGenerations: 60,
        saIterations: 200,
        enablePrediction: true,
        environment: {hourOfDay: 10, weather: 'SUNNY', isWeekend: false},
        vehicleCount: 2,
        vehicleMaxLoad: 100,
        vehicleSpeedKmPerMin: 0.5,
        merchantWeightKg: 20,
        merchantServiceMin: 10,
    },
    /** 列表页默认分页大小 */
    table: {
        pageSize: 10,
        pageSizes: [10, 20, 50],
    },
})

export default appConfig
