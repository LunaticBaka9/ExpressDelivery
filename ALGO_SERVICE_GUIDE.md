# `algo-service` 架构与核心算法（遗传算法 GA / 模拟退火 SA）详解

本文档面向《人工智能基础》与《数据结构》课程设计答辩与代码阅读，系统讲解 `algo-service` Python 算法微服务的模块划分、端到端数据流，以及 **遗传算法（GA）** 和 **模拟退火（SA）** 的详细执行流程。

---

## 一、整体定位与目录结构

`algo-service` 是一个基于 **Python + FastAPI + Pydantic** 的**无状态纯计算微服务**（不直接连接 MySQL）：

- 上游 **Spring Boot 后端** 负责从数据库读取配送中心、商家、商品与车辆数据，组装成标准 JSON 快照，通过 HTTP POST 发给 `algo-service`；
- `algo-service` 在内存中瞬时构建路网并执行五大 AI 模块，计算完成后将路线、预计到达时间、收敛历史与规则校验报告返回给 Spring Boot 和 Vue 前端可视化。

```text
algo-service/
├── requirements.txt           # 依赖清单（fastapi, uvicorn, pydantic, numpy, networkx, scikit-learn, pytest）
├── app/
│   ├── main.py                # FastAPI 入口：/health、/api/algo/search、/api/algo/plan
│   ├── schemas.py             # Pydantic 数据契约：请求/响应 JSON 校验模型
│   ├── predict/
│   │   └── predictor.py       # [任务4 机器学习] 随机森林回归预测路网拥堵系数 traffic_factor
│   ├── search/
│   │   └── pathfinder.py      # [任务1 搜索规划] Dijkstra / A* 搜索 + 全源最短路径/时间矩阵
│   ├── rules/
│   │   └── rule_engine.py     # [任务3 知识推理] 产生式规则校验载重、时间窗与加急件顺序
│   ├── optimize/
│   │   └── solvers.py         # [任务2 智能优化] Greedy 基线 + 遗传算法 GA + 模拟退火 SA
│   └── pipeline/
│       └── planner.py         # [任务5 综合集成] 总编排器，串联全部 4 个模块形成闭环
└── tests/
    └── test_api.py            # FastAPI 接口与算法自动化测试
```

---

## 二、端到端五步流水线（`pipeline/planner.py`）

当收到一次 `POST /api/algo/plan` 综合规划请求时，`run_delivery_plan()` 按以下 5 个阶段依次编排执行：

```mermaid
flowchart LR
    Req["PlanRequest JSON<br/>(节点/路段/车辆/环境特征)"] --> S1
    S1["Step 1: 随机森林预测<br/>predict/predictor.py<br/>输出拥堵系数 traffic_factor"] --> S2
    S2["Step 2: 建图与全源矩阵<br/>search/pathfinder.py<br/>Dijkstra 预计算距离/耗时/路径矩阵"] --> S3
    S3["Step 3: 智能优化排序<br/>optimize/solvers.py<br/>GA / SA / Greedy 寻优"] --> S4
    S4["Step 4: 最优解解码<br/>decode_and_evaluate()<br/>切分多车路线与到达时间表"] --> S5
    S5["Step 5: 规则推理校验<br/>rules/rule_engine.py<br/>输出合规报告与违规明细"] --> Resp["PlanResponse JSON"]
```

### 各支撑模块简述

1. **任务 4 · 机器学习预测（`app/predict/predictor.py`）**
   - 模型：`RandomForestRegressor(n_estimators=30, random_state=42)`，服务启动时自动完成离线训练。
   - 输入特征：`[小时(0~23), 天气编码(SUNNY=0/FOGGY=1/RAINY=2/SNOWY=3), 是否周末(0/1)]`。
   - 输出结果：路网通行时间缩放系数 `traffic_factor`（畅通约 `1.0`，工作日早晚高峰 + 雨雪天气可达 `1.5+`），用于动态修正每条路段的实际耗时。
2. **任务 1 · 搜索与规划（`app/search/pathfinder.py`）**
   - 统一最小堆搜索框架，时间复杂度 $O((V+E)\log V)$：
     - **Dijkstra**：优先队列键 $f(v) = g(v)$（仅累计实际路径距离）；
     - **A\***：优先队列键 $f(v) = g(v) + h(v, \text{end})$，其中 $h$ 为二维平面欧氏距离。
   - **全源矩阵预计算（`build_all_pairs_matrix`）**：在优化前一次性算出配送中心与所有配送点两两之间的 `dist_matrix`、`time_matrix` 和展开路径 `path_matrix`。这样下游 GA/SA 在数百上千次迭代中只需 $O(1)$ 查表，彻底避免在优化循环内重复搜图。
3. **任务 3 · 知识表示与规则推理（`app/rules/rule_engine.py`）**
   - 使用产生式规则（`IF-THEN`）显式建模业务约束：
     - **硬约束 R1（`CAPACITY_LIMIT`）**：`IF 车辆载重 > 最大载重 THEN 不可行`，罚分 $= 500 + 10 \times \text{超载量}$；
     - **硬约束 R2（`TIME_WINDOW_LATE`）**：`IF 到达时间 > 最晚时间窗 THEN 不可行`，罚分 $= 300 + 5 \times \text{超时分钟}$；
     - **软约束 R3（`PRIORITY_ORDER`）**：`IF 加急件(priority>=3)排在普通件(priority==1)之后 THEN 告警`，罚分 $= 40$。

---

## 三、解的编码、解码与适应度（代价）函数

遗传算法（GA）、模拟退火（SA）和贪心基线（Greedy）共用同一套编码与评估函数 `decode_and_evaluate()`（位于 `app/optimize/solvers.py`）：

### 1. 排列编码（Permutation Encoding）
假设除配送中心外有 $N$ 个配送点，则一个“染色体 / 候选状态”就是长度为 $N$ 的**不重复站点编号排列**，例如：
```python
order = ["B01", "C01", "D01", "E01"]
```
优势：天然保证每个站点“恰好被访问一次”，无漏送、无重复送。

### 2. 多车路线解码流程
1. **按载重切分车辆**：依次将 `order` 中的站点装入当前车辆；若装入下一站会超出 `vehicle.max_load` 且仍有空余车辆，则切分给下一辆车（最后一辆车兜底接收剩余站点，若超载由规则引擎给出硬惩罚）。
2. **首尾闭环与查表累加**：每辆车首尾补上配送中心编号，形成 `[center, s1, s2, ..., center]`；查矩阵累计总路程 `total_distance`、实际通行耗时与展开后的物理全路径 `full_path`。
3. **时间窗等待与卸货**：若车辆早于站点最早允许时间 `earliest_minute` 到达，则原地等待至开窗时刻再计入卸货耗时 `service_min`。

### 3. 统一适应度（代价）公式
$$\text{Cost} = \text{总路程 } D + 0.2 \times \text{总耗时 } T + \text{规则引擎总惩罚分 } P_{\text{rule}}$$

- 代价**越小越优**；
- 因为硬约束罚分（300~500+）远大于路程与时间权重，GA 和 SA 会自然淘汰超载/超时解，优先寻找**合法可行且总路程/耗时更短**的配送方案。

---

## 四、遗传算法（GA）完整流程详解

对应源码：`app/optimize/solvers.py` → `solve_ga()`。

遗传算法模拟生物界“物竞天择、适者生存”，通过维护一个**群体（Population）**并行探索多个解区域，核心参数为种群规模 `pop_size = 24`、进化代数 `generations = 60`（可由前端调节）。

```mermaid
flowchart TD
    A["Step 1: 边界检查 (站点数 <= 1 直接返回)"] --> B
    B["Step 2: 混合初始化种群<br/>23 个随机排列 + 1 个贪心热启动种子"] --> C
    C["Step 3: 全种群适应度评估<br/>调用 decode_and_evaluate() 按代价升序排序<br/>刷新全局最优 & 记录收敛历史 history"] --> D
    D{"达到最大代数<br/>generations?"}
    D -- 是 --> E["返回全局最优排列 best_ind 与收敛曲线 history"]
    D -- 否 --> F["Step 4: 精英保留 (Elitism)<br/>直接保留前 25% (至少 2 个) 最优个体"]
    F --> G["Step 5: 顺序交叉 (OX)<br/>从精英池抽双亲 p1, p2 繁衍合法子代"]
    G --> H["Step 6: 交换变异 (25% 概率)<br/>随机互换子代两个基因位，防止早熟"]
    H --> I["补齐 24 个个体生成新一代种群"]
    I --> C
```

### 核心步骤拆解

1. **混合初始化（随机多样性 + 贪心热启动）**
   - 随机打乱生成 24 条染色体，并用 `solve_greedy()` 产出的优质解替换 `population[0]`；
   - 既保留全局搜索的多样性，又让第 1 代起点足够好，收敛曲线更平滑。
2. **适应度评估与精英保留（Elitism）**
   - 每代计算 24 个个体的 `fitness_cost` 并升序排列，直接将前 `max(2, pop_size // 4)`（即前 6 个）精英原样复制到下一代；
   - **效果**：保证每代全局最优值单调不增（绝不会因交叉变异而退化）。
3. **顺序交叉（Order Crossover, OX）**
   - 普通单点交叉直接拼接两段排列会导致站点重复或丢失，因此针对排列编码必须使用 **OX 交叉**。
   - **图解示例**：
     - 双亲：`p1 = [B01, C01, D01, E01]`，`p2 = [E01, B01, D01, C01]`
     - 随机切中区间 `[1, 2]`：
       1. 原位继承 `p1[1..2]` → `child = [None, C01, D01, None]`
       2. 按 `p2` 顺序提取未出现的基因 → `fill = [E01, B01]`
       3. 依次填入空位 → `child = [E01, C01, D01, B01]`（合法无重复！）
4. **交换变异（Swap Mutation）**
   - 以 `25%` 的概率随机选择子代中的两个位置 `(i, j)` 互换，帮助种群跳出局部最优陷阱。

---

## 五、模拟退火（SA）完整流程详解

对应源码：`app/optimize/solvers.py` → `solve_sa()`。

模拟退火受金属高温缓慢退火结晶启发，与 GA 维护整个种群不同，SA 只维护**单个当前状态 `cur`** 和**历史最优解 `best`**，依靠“高温允许接收差解、低温逐步收敛”的机制跳出局部极小值。核心参数：初始温度 `T0 = 100.0`、降温系数 `cooling = 0.97`、默认迭代 `iterations = 200`。

```mermaid
flowchart TD
    A["Step 1: 边界检查 (站点数 <= 1 直接返回)"] --> B
    B["Step 2: 初始化状态与温度<br/>cur = best = 贪心初始解<br/>T = 100.0, alpha = 0.97"] --> C
    C["Step 3: 邻域扰动 (2-swap)<br/>随机交换 cur 中两个站点产生候选解 cand"] --> D
    D["Step 4: 计算能量差<br/>delta = Cost(cand) - Cost(cur)"] --> E
    E{"Step 5: Metropolis 准则<br/>delta < 0 或 rand() < exp(-delta / T)?"}
    E -- 是 --> F["接收新解 cur = cand<br/>若 cur_cost < best_cost 则更新 best"]
    E -- 否 --> G["保持当前解 cur 不变"]
    F --> H["Step 6: 指数降温 T = T * 0.97<br/>记录 best_cost 到 history"]
    G --> H
    H --> I{"达到迭代次数<br/>iterations?"}
    I -- 否 --> C
    I -- 是 --> J["返回历史最优解 best 与收敛曲线 history"]
```

### 核心机制拆解

1. **邻域扰动（2-swap）**
   - 复制当前排列 `cur`，随机挑选两个下标 `i, j` 交换，得到一个邻域候选解 `cand`。
2. **能量差 $\Delta E$ 与 Metropolis 概率接收准则**
   - 定义系统能量 $E = \text{fitness\_cost}$，能量差 $\Delta E = E(\text{cand}) - E(\text{cur})$：
     - **当 $\Delta E < 0$**（候选解更优）：100% 接收新解；
     - **当 $\Delta E \ge 0$**（候选解更差）：以 Boltzmann 概率接收：
       $$P = \exp\left(-\frac{\Delta E}{T}\right)$$
   - **为什么有效？**
     - **退火前期（$T$ 较大）**：即使 $\Delta E > 0$，$e^{-\Delta E / T}$ 依然较大，算法敢于接受“暂时变差”的解，从而翻过能量势垒、逃离局部最优；
     - **退火后期（$T \to 0$）**：$e^{-\Delta E / T} \to 0$，几乎拒绝一切差解，转为在已找到的优质盆地内做精细寻优。
3. **为什么同时维护 `cur` 和 `best`？**
   - 因为高温阶段 `cur` 可能会接收较差解，必须用独立的 `best` 随时锁住历史上发现过的最优方案，避免最终返回时丢失好解。

---

## 六、三种求解器横向对比（答辩速查）

| 对比维度 | Greedy（贪心基线） | GA（遗传算法） | SA（模拟退火） |
| :--- | :--- | :--- | :--- |
| **搜索范式** | 一步贪心构造单解 | 多解群体并行进化 | 单解邻域轨迹迭代 |
| **默认评估次数** | 1 次 | $24 \times 60 = 1440$ 次 | $200$ 次（耗时更低） |
| **跳出局部最优机制** | 无（易陷入局部最优） | 精英保留 + OX 顺序交叉 + 25% 交换变异 | 高温 Metropolis 概率接收差解 + 指数降温 |
| **收敛曲线特点** | 单点基线值 | 单调阶梯式下降 | 依托 `best` 记录单调下降 |
| **在项目中的作用** | 效果对比基线 + 热启动初始种子 | 求解质量最稳的主力优化器 | 轻量化优化器，适合与 GA 做实验对比 |

---

## 七、本地启动与测试验证

```bash
# 1. 启动 FastAPI 算法微服务（默认监听 8000 端口）
cd algo-service
.venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload

# 2. 浏览器查看 Swagger 在线文档
# http://localhost:8000/docs

# 3. 运行算法与接口自动化测试
cd algo-service
.venv/bin/python -m pytest -v tests/test_api.py
```
