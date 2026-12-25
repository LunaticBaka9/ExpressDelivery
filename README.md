# ExpressDelivery —— 快递配送服务与智能路径规划系统

## 一、项目介绍

**ExpressDelivery（快送智配）** 是一套面向城市末端快递配送场景的前后端分离全栈 Web 应用系统，围绕「1 个配送中心 + 多个合作商家配送点 + 多辆配送车辆」的实际业务环境，打通了**基础资料维护、双向无向路网管理、智能路径规划与优化、运单全生命周期履约、普通用户包裹追踪**五大核心业务链路。

系统采用三端协同架构与混合持久化方案：

- **前端应用（`front/`）**：基于 **Vue 3 + Vue Router 5 (History 模式) + Element Plus + Axios + Vite 8** 构建，按角色动态裁剪菜单与路由守卫，支持交互式路网拓扑画布、路径规划收敛曲线、运单物流时间线抽屉以及 Excel/CSV 表格导入导出。
- **后端业务服务（`backend/`）**：基于 **Spring Boot 4.2 + MyBatis-Plus 3.5 + Java 21 + MySQL 8.4** 构建，内置自研 **HMAC-SHA256 无状态令牌认证** 与 `@RequireRoles` 接口级四角色权限拦截（系统管理员 `ADMIN`、合作商家 `MERCHANT`、配送员 `COURIER`、普通用户 `CUSTOMER`），并采用 **MySQL + 本地 JSON 原子文件快照** 的混合存储模式（`hybrid`），同时在核心业务中落地了带权无向图、链地址哈希表、双向链表、顺序栈、循环队列与优先队列等自研数据结构。
- **Python 算法微服务（`algo-service/`）**：基于 **FastAPI + scikit-learn + NetworkX + NumPy** 构建的无状态纯计算服务，串联「随机森林路况拥堵预测 → 无向图 Dijkstra / A* 最短路与 BFS 连通性体检 → 遗传算法（GA）/ 模拟退火（SA）/ 贪心（Greedy）多车路径优化 → 产生式规则引擎校验 → 双向链表局部动态插单调序」完整规划流水线。

---

## 二、启动方式

### 1. 环境准备

- **JDK**：Java 21+
- **Node.js**：Node.js 20+（含 npm）
- **Python**：Python 3.10+（推荐 3.11 / 3.12 / 3.14）
- **数据库**：MySQL 8.0+（默认配置端口 `3306`，库名 `express-delivery`，账号/密码可在 `backend/src/main/resources/application.yaml` 中修改）

### 2. 初始化数据库

创建数据库并导入初始化表结构（若使用 Docker / 本地 MySQL，请先确保服务已启动）：

```bash
mysql -u root -p < database/express-delivery.sql
# 如需补充完整的无向道路表与商家关联列（后端启动时也会自动引导检查）
mysql -u root -p express-delivery < backend/src/main/resources/schema.sql
```

> 说明：后端默认开启 `storage.mode=hybrid` 与 `storage.auto-bootstrap=true`，首次启动时会自动检查 `road_edges` 表结构，并将 `backend/data/*.json` 中的演示数据与 MySQL 双向同步。

### 3. 启动 Python 算法微服务（端口 `8000`）

```bash
cd algo-service

# 首次运行需创建虚拟环境并安装依赖
python3 -m venv .venv
source .venv/bin/activate          # Windows PowerShell: .venv\Scripts\Activate.ps1
pip install -r requirements.txt

# 启动 FastAPI 服务
uvicorn app.main:app --host 127.0.0.1 --port 8000 --reload
```

验证服务存活：访问 `http://127.0.0.1:8000/health`，返回 `{"status":"ok","service":"algo-service"}` 即成功。

### 4. 启动 Spring Boot 后端服务（端口 `8080`）

新开一个终端窗口：

```bash
cd backend

# Linux / macOS
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

验证服务存活：访问 `http://127.0.0.1:8080/actuator/health`，返回 `{"status":"UP"}` 即成功。

### 5. 启动 Vue 3 前端服务（端口 `5173`）

新开一个终端窗口：

```bash
cd front

# 首次运行安装前端依赖
npm install

# 启动 Vite 开发服务器（自动将 /api 代理至 http://localhost:8080）
npm run dev
```

启动完成后，在浏览器打开 **`http://localhost:5173`** 即可使用。

### 6. 默认演示账号

| 角色 | 角色标识 | 用户名 | 密码 | 主要可用功能 |
| :--- | :--- | :--- | :--- | :--- |
| 系统管理员 | `ADMIN` | `admin` | `123456` | 全量模块：基础资料、道路封控/撤销、路径规划、运单调度、用户管理、数据结构分析 |
| 合作商家 | `MERCHANT` | `merchant_fresh` / `merchant_med` | `123456` | 运营概览、本店商家与商品维护、创建/取消运单与确认发货 |
| 配送员 | `COURIER` | `courier_01` / `courier_02` | `123456` | 运营概览、路径规划与搜索、登记中转/到站、开始派送与确认签收 |
| 普通用户 | `CUSTOMER` | `test`（或自主注册） | `test` | 「我的包裹」页面查询本人运单状态与倒序物流轨迹时间线 |

---

## 三、项目结构

```text
ExpressDelivery/
├── front/                              # Vue 3 + Element Plus 前端工程（端口 5173）
│   ├── index.html                      # 应用入口 HTML
│   ├── package.json                    # 前端依赖与脚本定义
│   ├── vite.config.js                  # Vite 配置与 /api 反向代理
│   └── src/
│       ├── api/                        # 按业务模块拆分的 REST 接口封装
│       ├── app/                        # 路由定义（routes.js）、角色守卫与启动引导
│       ├── components/                 # 通用业务组件（路网画布、规划结果、图表等）
│       ├── composables/                # Vue 组合式状态逻辑（认证、运单、规划场景等）
│       ├── domain/                     # 前端领域模型与表单/场景校验器
│       ├── features/                   # 页面 Schema、枚举与示例场景配置
│       ├── infra/                      # Axios 客户端封装、令牌持久化与错误归一化
│       ├── layouts/                    # AuthLayout 认证布局与 AppLayout 工作台布局
│       └── views/                      # 业务视图页面（登录/概览/规划/运单/道路/我的包裹等）
├── backend/                            # Spring Boot 4.2 后端工程（端口 8080）
│   ├── pom.xml                         # Maven 依赖与 Java 21 构建配置
│   ├── data/                           # 本地 JSON 混合持久化数据快照（含 waybills.json）
│   └── src/
│       ├── main/java/com/lunaticbaka/backend/
│       │   ├── auth/                   # HMAC-SHA256 令牌服务、角色注解与鉴权拦截器
│       │   ├── common/                 # 统一返回体 Result<T> 与全局异常处理
│       │   ├── controller/             # REST 控制器（认证/运单/规划/道路/基础资料/导入导出）
│       │   ├── datastructure/          # 自研数据结构（无向图/哈希表/双向链表/栈/队列/堆）
│       │   ├── dto/                    # 请求与响应数据传输对象
│       │   ├── entity/                 # 领域实体与状态枚举
│       │   ├── graph/                  # 纯双向无向路网图模型与对称性校验
│       │   ├── mapper/                 # MyBatis-Plus 数据访问层接口
│       │   ├── service/                # 业务编排、运单状态机、路网可达性与撤销历史服务
│       │   └── storage/                # JSON 原子存储、启动引导与 Excel/CSV 交换服务
│       ├── main/resources/
│       │   ├── application.yaml        # 数据源、算法服务地址、混合存储与鉴权配置
│       │   └── schema.sql              # 完整 MySQL 表结构脚本
│       └── test/                       # 后端 JUnit 单元测试套件（38 个测试用例）
├── algo-service/                       # Python FastAPI AI 算法微服务（端口 8000）
│   ├── requirements.txt                # Python 依赖清单
│   ├── app/
│   │   ├── main.py                     # FastAPI 入口与 /api/algo/* 接口定义
│   │   ├── schemas.py                  # Pydantic 请求/响应数据契约
│   │   ├── predict/                    # 随机森林路况拥堵系数预测模块
│   │   ├── search/                     # 无向图 Dijkstra / A* 最短路与 BFS/DFS 连通性检测
│   │   ├── optimize/                   # GA 遗传算法、SA 模拟退火与 Greedy 贪心求解器
│   │   ├── rules/                      # 载重、时间窗与优先级产生式规则校验引擎
│   │   ├── datastructure/              # 配送路线双向链表（支持动态插单/撤单/调序）
│   │   └── pipeline/                   # 端到端配送规划综合流水线
│   └── tests/                          # pytest 算法与接口自动化测试（14 个测试用例）
├── database/
│   └── express-delivery.sql            # MySQL 初始数据库转储脚本
├── ALGO_SERVICE_GUIDE.md               # 算法微服务接口与调优详细文档
└── README.md                           # 项目说明文档
```

---

## 四、测试验证

项目内置完整的自动化测试套件，可在修改代码后快速回归验证：

```bash
# 1. 运行 Python 算法微服务测试（14 项用例）
cd algo-service && PYTHONPATH=. .venv/bin/pytest -v

# 2. 运行 Spring Boot 后端单元测试（38 项用例）
cd backend && ./mvnw test

# 3. 验证前端生产构建
cd front && npm run build
```

---

## 五、核心技术栈一览

| 层次 | 主要技术与框架 |
| :--- | :--- |
| 前端表现层 | Vue 3.5、Vue Router 5（History 模式）、Element Plus 2.14、Axios、Vite 8 |
| 后端业务层 | Java 21、Spring Boot 4.2、MyBatis-Plus 3.5、Apache POI 5.4、HMAC-SHA256 无状态认证 |
| AI 算法微服务 | Python 3、FastAPI、Uvicorn、Pydantic v2、scikit-learn、NumPy、NetworkX |
| 数据存储层 | MySQL 8.4 + 本地 JSON 原子文件快照（Hybrid 混合持久化）+ Excel / UTF-8 CSV 批量交换 |
