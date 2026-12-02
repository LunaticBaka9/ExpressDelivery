# 快送智配 · 快递配送路径规划系统（前端）

基于 **Vue 3 + Vite 8 + Element Plus** 的配送规划工作台，配合仓库中的 `backend`（Spring Boot，默认 8080）与 `algo-service`（Python/FastAPI，默认 8000）使用。前端覆盖需求中的五项任务：路径搜索、GA/SA 智能优化、规则引擎结果展示、拥堵预测参数与综合集成。

---

## 1. 快速开始

前置条件：Node.js `^20.19.0 || >=22.12.0`（Vite 8 要求）、Spring Boot 后端（8080）、Python 算法服务（8000）。

```bash
cd front
npm install
npm run dev        # http://localhost:5173
npm run build      # 生产构建，输出 dist/
npm run preview    # 预览生产构建（生产部署需自行把 /api 反向代理到后端）
```

开发服务器已把 `/api` 代理到后端，可用环境变量覆盖目标地址：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_PROXY_TARGET` | `http://localhost:8080` | 开发代理的后端地址（例如联调 mock 服务） |
| `VITE_API_BASE_URL` | `/api` | 前端请求基础路径 |
| `VITE_API_TIMEOUT` | `15000` | 请求超时（毫秒） |

> 后端未启动时，配送规划页仍可点击「加载示例场景」体验配置与算法参数；但「运行配送规划」「搜索路径」仍需后端与算法服务在线。

---

## 2. 页面功能

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/dashboard` | 运营概览 | 配送中心 / 商家 / 商品统计、库存预警、高优先级商家、五项系统能力入口 |
| `/plan` | 配送规划 | ① 场景与参数（中心/商家导入、站点表、车队、路网、算法与环境）② 最短路径（Dijkstra/A*）③ 规划结果（KPI、路线图、收敛曲线、车辆路线、规则报告） |
| `/centers` | 配送中心管理 | 基础信息、坐标、仓储容量与运力参数 CRUD |
| `/merchants` | 商家管理 | 配送点坐标、优先级、营业时间 CRUD |
| `/products` | 商品管理 | 分类、重量、体积、库存 CRUD |
| `/users` | 用户管理 | 管理员/顾客/配送员/商家账号 CRUD |

### 界面预览

| 运营概览 | 配送规划 · 场景配置 |
| --- | --- |
| ![运营概览](docs/screenshots/dashboard.png) | ![场景配置](docs/screenshots/plan-config.png) |

| 配送规划 · 结果总览 | 配送规划 · 车辆路线与规则校验 |
| --- | --- |
| ![规划结果](docs/screenshots/plan-result.png) | ![路线详情](docs/screenshots/plan-result-detail.png) |

| 最短路径搜索 | 硬约束违规示例 |
| --- | --- |
| ![路径搜索](docs/screenshots/path-search.png) | ![规则违规](docs/screenshots/rule-violation.png) |

> 截图来自本地 Mock 后端 + 真实 Python 算法服务的联调环境，数据仅用于演示界面。

规划结果包含：

- **KPI**：总里程、最晚返回时刻、配送点/路线数、预测拥堵系数；
- **路线图**：按车辆着色的 SVG 路线，无需地图/图表第三方依赖；
- **收敛曲线**：GA/SA 每代最优代价折线；
- **车辆路线卡**：停靠顺序、优先级、预计到达时刻；
- **规则报告**：载重 / 时间窗 / 优先级违规明细与罚分。

---

## 3. 目录结构与职责

严格遵循“UI / 业务逻辑 / 数据存储分离”，目录按层划分：

```
src/
├── main.js                     入口，只调用组合根
├── App.vue                     根组件，只挂载布局
├── style.css                   全局主题变量与通用页面骨架
├── config/
│   └── app-config.js           运行期配置（API 地址、超时、算法默认参数）
├── infra/
│   ├── http-client.js          HTTP 客户端工厂（axios 可注入）
│   └── api-error.js            统一错误类型与错误归一化
├── api/                        数据访问层（每个资源一个工厂函数）
│   ├── center-api.js  merchant-api.js  product-api.js  user-api.js  plan-api.js
├── services/
│   └── service-container.js    组合根：装配 HTTP + 各资源 API
├── app/
│   ├── bootstrap.js            组合根：注入服务、注册插件与全局图标
│   ├── provide-keys.js         provide/inject 注入键
│   ├── create-app-router.js    路由实例工厂（history 可注入）
│   └── routes.js               路由表 + 导航派生数据
├── layouts/                    布局壳（侧边栏、页头、折叠与响应式）
├── components/
│   ├── common/StatCard.vue     通用指标卡
│   ├── crud/                   通用 CRUD 页面装配（工具栏 / 表格 / 表单弹窗 / 页面）
│   └── plan/                   规划场景编辑、结果可视化组件
├── composables/                有状态流程编排（不含 UI）
│   ├── use-services.js         消费服务容器（依赖注入）
│   ├── use-crud-resource.js    通用 CRUD 状态机
│   ├── use-reference-data.js   基础数据并行加载
│   ├── use-scenario-editor.js  规划场景编辑状态
│   ├── use-plan-runner.js      规划运行编排（校验→请求→归一化）
│   ├── use-path-search.js      最短路径搜索编排
│   └── use-async-task.js       通用异步任务状态机
├── domain/                     纯业务逻辑（无 Vue / 无网络）
│   ├── dashboard/              仪表盘指标派生
│   └── plan/                   站点/车辆/路网工厂、请求构建、校验、结果归一化、几何计算
├── features/                   页面元数据与静态数据
│   ├── shared/enums.js         状态/优先级/角色枚举
│   ├── center|merchant|product|user/*-schema.js   实体表格与表单 schema
│   ├── plan/constants.js       算法/天气/配色等选项
│   ├── plan/sample-scenario.js 内置示例场景
│   └── dashboard/capabilities.js
├── utils/                      纯工具（格式化、时间转换、行过滤/分页）
└── views/                      页面级组件（只做组合与交互提示）
```

### 分层调用关系

```
views ──装配──> components（props / emits，纯 UI）
  │
  ├──use──> composables ──调用──> domain（纯函数：校验/构建/归一化/几何）
  │                │
  │                └──注入──> services.xxx（数据访问）
  │
  └──useServices()──> services 容器 ──> infra/http-client ──> api/*
                                   ▲
app/bootstrap.js（唯一装配点）──────┘
```

**依赖注入约定**

- `app/bootstrap.js` 创建服务容器并通过 `app.provide(SERVICES_KEY, services)` 注入；
- 页面 / composable 通过 `useServices()` 取得 API，禁止直接 `import axios` 或硬编码接口地址；
- `usePlanRunner({ planApi })`、`useCrudResource(api)`、`usePathSearch({ planApi })` 的依赖全部由参数注入，便于替换为假实现做单元测试；
- 通用组件只接收 `schema`、`model`、`data` 等 props，通过 `emit` 上报事件；
- 业务规则只存在于 `domain/`，页面只负责“把状态交给组件展示”。

---

## 4. 与后端接口约定

后端统一返回 `Result<T>`：`{ code, message, data }`。`infra/http-client.js` 自动解包 `data`，`code !== 200` 转成 `ApiError`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/POST/PUT/DELETE | `/api/centers[/{id}]` | 配送中心 CRUD，支持 `activeOnly` |
| GET/POST/PUT/DELETE | `/api/merchants[/{id}]` | 商家 CRUD，支持 `centerId` |
| GET/POST/PUT/DELETE | `/api/products[/{id}]` | 商品 CRUD，支持 `merchantId` / `category` |
| GET/POST/PUT/DELETE | `/api/users[/{id}]` | 用户 CRUD，支持 `role` |
| POST | `/api/plan/search` | 最短路径（`dijkstra` / `astar`） |
| POST | `/api/plan/run` | 配送规划（`GA` / `SA` / `GREEDY`） |

算法请求/响应字段使用 `snake_case`（如 `center_no`、`total_distance`、`rule_report`），转换集中在 `domain/plan/plan-request.js` 与 `domain/plan/plan-result.js`，页面与 API 层不感知字段命名。

**关于 `total_time_min`**：算法服务返回的是“当日分钟数”（含等待时间窗），因此前端按**返回时刻**展示（如 `10:46`），多车结果取最晚返回时刻作为完成时刻，而不是把多车分钟数相加。

---

## 5. 扩展指南

| 需求 | 修改位置 |
| --- | --- |
| 新增一个可管理实体 | `api/xxx-api.js` + `services/service-container.js` + `features/xxx/xxx-schema.js` + `views/XxxView.vue` + `app/routes.js` |
| 调整表格列 / 表单字段 | 只改 `features/*/*-schema.js`，通用 CRUD 组件自动生效 |
| 新增算法参数 | `features/plan/constants.js` + `components/plan/AlgorithmSettings.vue` + `domain/plan/plan-request.js` |
| 新增结果可视化 | 在 `domain/plan/` 增加纯函数几何/指标模块，再写只负责绘制的组件 |
| 更换后端地址 | 环境变量 `VITE_PROXY_TARGET` / `VITE_API_BASE_URL`，无需改代码 |

---

## 6. 注释与代码规范

- 每个模块文件头部注释说明：**模块职责 / 使用方式 / 依赖/设计说明**；
- 关键函数标注参数与返回值（JSDoc 风格）；
- 单文件单一职责：UI 组件不写业务算法，composable 不写模板，domain 不依赖 Vue；
- 依赖通过参数或注入获取，不在业务代码中硬编码后端地址与接口路径。

---

## 7. 构建与验证

```bash
npm run build
```

本项目已完成以下验证（开发服务器 + Mock 后端 + 真实算法服务联调）：

- 构建通过（Vite 8）；
- 12 个页面/交互流程的 Headless Chrome 自动化检查通过，控制台无 error / warning；
- 示例场景 GA 规划返回 2 条可行路线，路线图、收敛曲线、规则报告均正常渲染；
- 将某配送点重量调整为 500kg 后，规则报告正确给出 `CAPACITY_LIMIT` 硬约束违规与罚分；
- GA / SA / GREEDY 三种算法均可运行并返回结果；
- 最短路径 Dijkstra 返回 `中心仓库 → 北苑站`（7.21 km / 14 分钟）；
- 四类实体新增、列表、筛选、分页正常，表格无横向裁切；
- 1024px 窄屏下侧边栏自动折叠，无页面级横向滚动。

> Element Plus 目前为全量引入（构建产物 gzip 约 394 KB）。如后续对首屏体积敏感，可改用 `unplugin-vue-components` 按需引入，该优化不影响本项目的分层结构。
