/**
 * 模块职责：仪表盘“快速开始”下方的核心功能卡片静态说明数据。
 */

export const CAPABILITIES = [
  {
    key: 'search',
    title: '路径查询',
    description: '计算站点间可达路径与行驶距离，查看中转节点与分段耗时。',
    icon: 'Guide',
    tone: 'blue',
  },
  {
    key: 'optimize',
    title: '路线规划',
    description: '综合车辆运力、配送时限与优先级，生成合理的多车配送方案。',
    icon: 'MagicStick',
    tone: 'purple',
  },
  {
    key: 'rules',
    title: '配送规则',
    description: '维护载重上限、配送时段与加急优先约束，实时核验方案可行性。',
    icon: 'SetUp',
    tone: 'orange',
  },
  {
    key: 'predict',
    title: '路况评估',
    description: '结合时段、天气与工作日条件评估通行状况，动态修正预计耗时。',
    icon: 'TrendCharts',
    tone: 'green',
  },
  {
    key: 'integration',
    title: '一键调度',
    description: '整合站点、车队与路网状态，快速完成配送方案测算与结果查看。',
    icon: 'Connection',
    tone: 'red',
  },
]
