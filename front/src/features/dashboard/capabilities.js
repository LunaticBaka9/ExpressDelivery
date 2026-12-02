/**
 * 模块职责：仪表盘“系统能力”静态说明数据，对应 README 中的五个任务目标。
 *
 * 使用方式：
 *   import { CAPABILITIES } from '../features/dashboard/capabilities.js'
 *   <div v-for="item in CAPABILITIES" :key="item.title">...</div>
 *
 * 说明：纯静态展示数据，与后端状态无关；修改文案只需改此处。
 */

export const CAPABILITIES = [
  {
    key: 'search',
    title: '路径搜索',
    description: 'Dijkstra / A* 算法在模拟路网中搜索最短配送路径。',
    tag: '搜索与规划',
    icon: 'Guide',
    tone: 'blue',
  },
  {
    key: 'optimize',
    title: '智能优化',
    description: '遗传算法与模拟退火优化总路程、总时间与车辆分配。',
    tag: '智能优化',
    icon: 'MagicStick',
    tone: 'purple',
  },
  {
    key: 'rules',
    title: '规则引擎',
    description: '产生式规则校验载重、时间窗与优先级顺序，输出可行性与罚分。',
    tag: '知识表示',
    icon: 'SetUp',
    tone: 'orange',
  },
  {
    key: 'predict',
    title: '需求预测',
    description: '随机森林根据时段、天气与周末预测路网拥堵系数。',
    tag: '机器学习',
    icon: 'TrendCharts',
    tone: 'green',
  },
  {
    key: 'integration',
    title: '系统集成',
    description: '预测 → 搜索 → 优化 → 规则校验全链路在规划页一键运行。',
    tag: '综合集成',
    icon: 'Connection',
    tone: 'red',
  },
]
