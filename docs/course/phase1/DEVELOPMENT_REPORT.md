# Phase 1 运单业务与物流追踪开发报告

> 本报告按最新要求合并原计划的审计、设计、接口、测试、AI 使用、差异和待办说明。代码未执行 `git commit`、`push`、`reset` 或 `clean`。

## 1. 审计结论

- 原项目没有运单、物流事件实体或对应前端页面；规划结果中的路径不是实际物流轨迹，未混用。
- 当前身份由 `AuthInterceptor` 校验 Token 后放入 `AuthContext`，运单服务只使用该上下文中的 `userId/role`，并在服务层再次检查角色和归属。
- 原公开注册允许商家/配送员自助注册，已改为仅 CUSTOMER；工作人员仍由管理员用户管理创建或授权，既有账号角色未批量修改。
- 原前端除用户管理外多数内部路由只有登录校验，已补角色元数据、完整 matched 链检查和角色首页；后端规划接口也限制为 ADMIN/COURIER。
- 原 JSON 服务已有临时文件和原子替换，已复用并补充运单文件、损坏/null/空文件错误处理。既有 MySQL + JSON hybrid 机制和 Python 算法核心未替换。

## 2. 已实现功能

### 后端

- 新增 `Waybill`、`TrackingEvent`、状态/事件枚举、创建/到站/分配 DTO 和脱敏响应 DTO。
- 状态机严格限制：
  `PENDING_SHIPMENT -> IN_TRANSIT -> ARRIVED -> OUT_FOR_DELIVERY -> DELIVERED`；待发货可取消，运输中可登记中转站，终态不可逆。
- 到站只能登记现有配送中心或商家站点；只有实际目的站才进入 ARRIVED。`currentStation` 是最近确认站点，不是 GPS 位置。
- ADMIN 可管理全部运单；MERCHANT 只能管理显式绑定商家的运单；COURIER 只能操作分配给自己的运单；CUSTOMER 只能读取本人运单和倒序轨迹。
- 重复到站、重复派送/签收/取消等按已保存结果幂等处理，不重复追加事件；重复运单号、跳状态、无效站点和越权均返回错误。
- 商家账号通过 `users.merchant_id` 显式关联商家，不按名称猜测。旧 CSV/Excel 用户列顺序兼容，新关联列追加在末尾。

### 前端

- `/my-parcels`：本人包裹搜索、状态/优先级筛选、分页、状态标签、最近站点、刷新、加载/空/错误提示、物流抽屉和倒序时间线。
- `/waybills`：真实创建、分配/改派、发货、到站、派送、签收、取消和轨迹查询，按钮按角色与状态显示。
- 新增共享 API、创建弹窗、物流抽屉、列表/轨迹 composable；未接入模拟数据。
- CUSTOMER 默认进入“我的包裹”，不能直接输入内部管理 URL；公开注册页面不再提供工作人员角色。

## 3. 数据结构与复杂度

| 结构/操作 | 实际调用位置与复杂度 |
| --- | --- |
| `WaybillHashTable<Waybill>` | `WaybillServiceImpl.waybillIndex` 持久保存生产索引；详情平均 O(1)，插入平均/均摊 O(1)，冲突走拉链，超过 0.75 负载因子两倍 rehash，扩容 O(N)，最坏冲突链 O(N)。 |
| `TrackingDoublyLinkedList<TrackingEvent>` | `Waybill.trackingEvents` 直接作为业务轨迹；尾部追加 O(1)，正/倒序遍历 O(E)，不使用标准库链表替代。 |
| 用户/工作人员列表 | 从哈希表 values 过滤并排序，过滤 O(N)，排序 O(N log N)；不是每次请求重建哈希索引。 |
| JSON 持久化 | 每次业务写入深拷贝并整体重写所有运单/事件，读写 O(N+E)，与内存链表 O(1) 追加是不同层次的成本。 |

`OrderPriorityHeap` 保持原实现，本阶段未新增生产调用；`DispatchCircularQueue` 继续服务于既有图/BFS（`NetworkReachabilityService`、`UndirectedRoadGraph`、`WeightedAdjacencyGraph`）。两类结构本身非线程安全，运单路径由公平读写锁保护，既有 BFS 使用局部对象。

## 4. 持久化与启动

- 默认新增 `backend/data/waybills.json`，内容为空数组，不混入模拟运单。
- 启动读取 JSON、校验运单号唯一、恢复哈希索引；链表通过 `@JsonCreator` 从事件数组重建，`@JsonValue` 只写数组，不保存 prev/next 指针。
- 写操作在同一把写锁中先校验，再在深拷贝上修改，文件保存成功后才替换内存索引；保存失败不返回业务成功，也不暴露未落盘修改。
- 空文件、JSON `null`、格式错误、重复运单号不会被静默当成空数据覆盖。保留原有临时文件 + 原子替换策略。
- `backend/data/demo/` 是独立演示快照：7 个账号、2 个配送中心、2 个商家站点、12 条覆盖全部状态的运单，含两用户和两配送员隔离。使用它时需隔离课程演示数据库，详见目录 README。

## 5. API 摘要

统一使用现有 `Result<T>`、`BusinessException` 和 `/api` 前缀：

- `GET /waybills/my`、`GET /waybills/my/{waybillNo}`、`GET /waybills/my/{waybillNo}/tracking`：CUSTOMER 本人数据。
- `GET /waybills`、`GET /waybills/{waybillNo}`、`GET /waybills/{waybillNo}/tracking?order=asc|desc`：内部按角色/归属查询。
- `GET /waybills/options`：站点、收件用户、配送员和商家轻量选项。
- `POST /waybills`；`/{waybillNo}/assign`、`ship`、`arrive`、`out-for-delivery`、`deliver`、`cancel`：按权限执行真实业务操作。

普通用户响应不返回其他用户 ID、商家/配送员内部关联或操作人 ID；身份不从请求体的 customerId 取得。

## 6. 真实验证记录

| 验证 | 命令/方式 | 结果 |
| --- | --- | --- |
| Java 全量测试 | `backend/ ./mvnw -Daether.system.named.factory=noop test` | **38 tests，0 failures，0 errors，0 skipped，退出码 0**。含权限、状态、重启、损坏文件、保存失败、并发创建/两线程到站更新、HTTP 合约和原有功能。 |
| 前端构建 | `front/ npm run build` | **退出码 0**，Vite 8.4.0，1769 modules；两个页面和抽屉均生成产物。仅有主包体积警告。 |
| Python 回归 | `algo-service/ .venv/bin/python -m pytest tests -q` | **8 passed**，1 个既有弃用警告；算法核心未修改。 |
| 真实 HTTP | 临时后端 `8081`、临时运单目录、有效签名测试会话 | **11 项断言通过**：创建、列表、详情、分配、发货、到站、重复到站、用户/配送员隔离、脱敏、未登录和顾客修改拒绝；实例已关闭。 |
| 差异检查 | `git diff --check` | 通过；正式 `backend/data/users.json` 最终与任务开始时一致。 |

说明：沙箱中直接 `./mvnw test` 最初受只读 `~/.m2` 命名锁影响，未进入测试；上述命令只通过命令行关闭该锁，没有修改项目构建配置。早期旧测试对公开配送员注册的预期已按新需求修正，最终全量结果以 38 项为准。

## 7. 尚未验证与演示条件

- 未使用浏览器执行真实登录后的点击、截图和窄屏视觉验收；前端已完成生产构建，后端已完成真实 HTTP 联调，不能把构建结果等同于全部页面交互已验收。
- 既有 hybrid 启动引导会按数据库状态同步五类旧快照，本阶段未重写该历史机制。使用演示目录时务必使用隔离数据库，避免污染正式账号或站点。
- 未增加 GPS、地图动画、轮询位置、新的路径规划或自动到站推断。

因此本阶段具备**后端接口和前端构建演示条件**；正式答辩前按下面的启动方式做一次浏览器人工验收即可，不需要再补核心状态或数据结构代码。

## 8. 启动方式

```bash
# 后端（沿用项目原有 MySQL 配置，在 backend 目录）
./mvnw spring-boot:run

# 前端（在 front 目录，代理默认 localhost:8080）
npm run dev
```

演示快照可在隔离数据库下使用 `--storage.data-dir=./data/demo`。普通用户登录后进入 `/my-parcels`，工作人员进入 `/dashboard` 后打开“运单管理”。

## 9. 修改文件清单与 AI 使用

### 后端修改/新增

- 修改：`auth/AuthTokenService.java`、`controller/PlanController.java`、`datastructure/TrackingDoublyLinkedList.java`、`datastructure/WaybillHashTable.java`、`entity/User.java`、`storage/DataBootstrapRunner.java`、`storage/JsonFileStorageService.java`、`storage/TabularDataExchangeService.java`、`src/main/resources/schema.sql`、`src/test/.../AuthAndRoleTest.java`。
- 新增：`controller/WaybillController.java`、`service/WaybillService.java`、`service/impl/WaybillServiceImpl.java`、`entity/{Waybill,WaybillStatus,TrackingEvent,TrackingEventType}.java`、`dto/waybill/*`、`data/waybills.json`、`data/demo/*`。
- 测试新增：`WaybillServiceTest`、`WaybillControllerTest`、`WaybillDemoFixtureTest`。

### 前端修改/新增

- 修改：`app/routes.js`、`app/create-app-router.js`、`services/service-container.js`、`features/user/user-schema.js`、`views/{DashboardView,LoginView,RegisterView,NotFoundView}.vue`。
- 新增：`api/waybill-api.js`、`views/{MyParcelsView,WaybillManagementView}.vue`、`components/waybill/*`、`composables/{use-waybill-list,use-waybill-tracking}.js`、`features/waybill/waybill-meta.js`。

AI 辅助范围：代码审计、运单 DTO/控制器/服务、权限与状态校验、既有结构接入和缺陷修复、JSON 测试、演示夹具、Vue 页面/路由/API、测试执行和本报告。既有 Python 规划算法、道路核心模型和其他业务功能未由 AI 替换；未伪造个人贡献或 Git 历史。本阶段没有留下 STUDENT_TODO、伪代码或空实现。
