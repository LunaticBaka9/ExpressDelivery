# 第一批交付总结：后端数据结构、文件存储与角色认证

## 一、交付概览与测试验证

| 模块 | 核心实现内容 | 自动化测试结果 |
| :--- | :--- | :--- |
| **1. 核心手写数据结构** | 带权邻接表图、二叉最大堆、链地址法扩容哈希表、带哨兵双向链表（附复杂度注释与运行指标方法） | `DataStructureTest`：4/4 PASSED |
| **2. 文件存储与 Excel/CSV** | `hybrid` 混合持久化（启动加载 + 写入原子同步）、UTF-8 BOM CSV & Apache POI `.xlsx` 双向导入导出、初始数据文件 | `StorageAndExchangeTest`：2/2 PASSED |
| **3. 角色认证与全局异常** | Token 登录/登出/个人资料与密码修改、`@RequireRoles` 权限拦截器、全局统一异常处理器、五套 Controller 角色分级 | `AuthAndRoleTest`：2/2 PASSED |

**执行命令与结果**：
```bash
mvn -f backend/pom.xml test -Dtest=DataStructureTest,StorageAndExchangeTest,AuthAndRoleTest
# 编译 44 个源文件 + 4 个测试文件 -> Tests run: 8, Failures: 0, Errors: 0 -> BUILD SUCCESS
```

---

## 二、按组员分发提交清单（便于多人独立 Commit）

你可将当前工作区文件按以下 3 个独立提交包分给组员分别提交（互不冲突，边界清晰）：

### 提交包 A：核心数据结构模块（建议分给负责数据结构与算法的组员）
- [WeightedAdjacencyGraph.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/datastructure/WeightedAdjacencyGraph.java)（带权邻接表图 + BFS 连通性检测）
- [OrderPriorityHeap.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/datastructure/OrderPriorityHeap.java)（二叉最大堆 / 紧急运单优先队列）
- [WaybillHashTable.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/datastructure/WaybillHashTable.java)（链地址法动态扩容哈希表）
- [TrackingDoublyLinkedList.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/datastructure/TrackingDoublyLinkedList.java)（带哨兵头尾双向链表）
- [DataStructureTest.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/test/java/com/lunaticbaka/backend/datastructure/DataStructureTest.java)（数据结构单元测试）

### 提交包 B：文件持久化与 Excel/CSV 导入导出模块（建议分给负责数据存储与表格处理的组员）
- [pom.xml](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/pom.xml)（新增 `poi-ooxml` 依赖）
- [application.yaml](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/resources/application.yaml)（`storage.mode: hybrid` 与 `auth` 配置）
- [JsonFileStorageService.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/storage/JsonFileStorageService.java)
- [TabularDataExchangeService.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/storage/TabularDataExchangeService.java)
- [DataBootstrapRunner.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/storage/DataBootstrapRunner.java)
- [DataTransferController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/DataTransferController.java)
- 4 个 `ServiceImpl` 的自动文件同步改动：[UserServiceImpl.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/impl/UserServiceImpl.java)、[DistributionCenterServiceImpl.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/impl/DistributionCenterServiceImpl.java)、[MerchantServiceImpl.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/impl/MerchantServiceImpl.java)、[ProductServiceImpl.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/impl/ProductServiceImpl.java)
- 预置数据文件：[users.json](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/data/users.json)、[centers.json](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/data/centers.json)、[merchants.json](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/data/merchants.json)、[products.json](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/data/products.json)
- [StorageAndExchangeTest.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/test/java/com/lunaticbaka/backend/storage/StorageAndExchangeTest.java)

### 提交包 C：角色认证、权限拦截与全局异常处理（建议分给负责权限与接口健壮性的组员）
- [BusinessException.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/common/BusinessException.java)
- [GlobalExceptionHandler.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/common/GlobalExceptionHandler.java)
- [RoleConstants.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/RoleConstants.java)
- [RequireRoles.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/RequireRoles.java)
- [AuthSession.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/AuthSession.java)
- [AuthContext.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/AuthContext.java)
- [AuthTokenService.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/AuthTokenService.java)
- [AuthInterceptor.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/AuthInterceptor.java)
- [WebMvcConfig.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/auth/WebMvcConfig.java)
- [AuthController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/AuthController.java)
- 权限标注更新：[UserController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/UserController.java)、[DistributionCenterController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/DistributionCenterController.java)、[MerchantController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/MerchantController.java)、[ProductController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/ProductController.java)、[PlanController.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/controller/PlanController.java)
- [AuthAndRoleTest.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/test/java/com/lunaticbaka/backend/auth/AuthAndRoleTest.java)

> **提示**：由于 `DataTransferController` 引用了 `@RequireRoles`，`JsonFileStorageService` 和 `TabularDataExchangeService` 引用了 `BusinessException`，建议组员按 **提交包 C（公共异常与认证）→ 提交包 A（数据结构）→ 提交包 B（文件存储与导入导出）** 的顺序提交合并，确保每一次 commit 都能独立通过 `mvn test`。

---

## 三、下一步（等你分完组员提交后由你提交的核心部分）
1. 落地 **运单调度全链路（`DeliveryOrder` + `OrderDispatchService` + `OrderController` + `NetworkController`）**，将 4 种核心数据结构真正接入“商家下单 → 最大堆派单 → AI 路径规划 → 配送员签收 → 双向链表轨迹撤销”主流程；
2. 升级 **Vue 3 前端**：登录页与三角色动态菜单、个人中心、运单调度与配送员工作台、Excel/CSV 导入导出按钮以及数据结构运行指标监控看板。
