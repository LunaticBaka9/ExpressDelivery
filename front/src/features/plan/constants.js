/**
 * 模块职责：配送规划页面的选项元数据（算法、天气、优先级、车辆配色、规则等级）。
 *
 * 使用方式：
 *   import { ALGORITHM_OPTIONS, WEATHER_OPTIONS } from '../features/plan/constants.js'
 *   <el-radio-group v-model="algorithm">
 *     <el-radio v-for="opt in ALGORITHM_OPTIONS" :key="opt.value" :value="opt.value">...</el-radio>
 *   </el-radio-group>
 *
 * 说明：纯静态数据；算法实现与规则逻辑在后端算法服务中，前端只负责选择与展示。
 */

export { PRIORITY_OPTIONS } from '../shared/enums.js'

/** 天气选项（与算法服务 EnvFeaturesDTO 的取值一致） */
export const WEATHER_OPTIONS = [
  { label: '晴天', value: 'SUNNY' },
  { label: '雨天', value: 'RAINY' },
  { label: '雾天', value: 'FOGGY' },
  { label: '雪天', value: 'SNOWY' },
]

/** 优化算法选项 */
export const ALGORITHM_OPTIONS = [
  { label: '遗传算法 GA', value: 'GA', hint: '种群进化搜索，适合多站点组合优化' },
  { label: '模拟退火 SA', value: 'SA', hint: '概率跳出局部最优，迭代速度快' },
  { label: '贪心算法 GREEDY', value: 'GREEDY', hint: '按最近距离逐步扩展，用作对照基线' },
]

/** 规则违规等级标签 */
export const RULE_SEVERITY_TAG = {
  HARD: { text: '硬约束', type: 'danger' },
  SOFT: { text: '软约束', type: 'warning' },
}

/** 多车辆路线配色（路线图按顺序取色） */
export const VEHICLE_COLORS = ['#2563eb', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4']

/** 单场景允许的最大车辆数，避免路线图与表格过载 */
export const MAX_VEHICLES = 6
