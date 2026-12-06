"""
任务 2：智能优化模块（optimize/solvers.py）

本模块解决带载重、时间窗与优先级约束的多车路径规划问题（CVRPTW），包含 4 个核心函数：
    1. decode_and_evaluate : 统一“解码 + 适应度评估”函数，把一个配送点排列切分成多车路线并打分；
    2. solve_greedy        : 贪心基线求解器（最近邻 + 优先级奖励），同时作为 GA 与 SA 的优质初始种子；
    3. solve_ga            : 遗传算法（Genetic Algorithm）求解器 —— 群体进化 + 精英保留 + OX 顺序交叉 + 交换变异；
    4. solve_sa            : 模拟退火（Simulated Annealing）求解器 —— 单解邻域搜索 + Metropolis 概率接收 + 指数降温。

解的编码方式（Permutation Encoding / 排列编码）：
    假设有 N 个待配送站点，则一个“染色体/候选解”就是一个长度为 N 的不重复站点编号排列，
    例如：order = ["B01", "C01", "D01", "E01"]。
    这种编码天然保证每个配送点“恰好被访问一次”，极大简化了交叉与扰动操作。
"""

import math
import random
from typing import Dict, List, Tuple
from app.rules.rule_engine import RuleEngine
from app.schemas import NodeDTO, VehicleDTO, VehicleRouteResult


def decode_and_evaluate(
    order: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
) -> Tuple[float, float, float, List[VehicleRouteResult]]:
    """
    核心解码与适应度（代价）评估函数 —— GA、SA、Greedy 三种算法共用同一把尺子。

    解码流程：
        1. 按顺序把排列 `order` 装车分配给每辆车：若下一站点加入会导致当前车辆超载，
           且还有剩余可用车辆，则切分给下一辆车（最后一辆车兜底接收剩余站点，超载交由规则引擎罚分）；
        2. 为每辆车首尾补上配送中心编号，形成闭环 `[center, s1, s2, ..., center]`；
        3. 查 `dist_matrix` / `time_matrix` / `path_matrix` 累加每段距离、时间并拼出物理全路径；
           若早于站点最早时间窗 `earliest_minute` 到达，则车辆原地等待至开窗再开始卸货（`service_min`）；
        4. 调用 `rule_engine.evaluate()` 计算硬/软约束总惩罚分 `total_penalty`；
        5. 计算综合目标代价（越小越优）：
               fitness_cost = 总路程 + 0.2 * 总耗时 + 规则总惩罚分
    """
    routes: List[VehicleRouteResult] = []
    vehicles_map = {v.vehicle_id: v for v in vehicles}
    idx = 0
    n = len(order)

    # ---------- 第 1 步：按车辆载重上限把巨型排列切分为多车子路线 ----------
    for v_idx, vehicle in enumerate(vehicles):
        stops: List[str] = []
        load = 0.0
        while idx < n:
            site_no = order[idx]
            w = nodes_map[site_no].weight
            is_last_vehicle = v_idx == len(vehicles) - 1
            # 当前车已有货且再装会超载，并且后面还有空车可用 -> 换下一辆车装
            if stops and (load + w > vehicle.max_load) and not is_last_vehicle:
                break
            stops.append(site_no)
            load += w
            idx += 1

        if not stops:
            continue

        # ---------- 第 2 步：首尾加配送中心，查表累加路程/时间与展开路径 ----------
        seq = [center_no] + stops + [center_no]
        full_path: List[str] = [center_no]
        total_dist = 0.0
        total_time = 0.0
        arrival_times: Dict[str, float] = {center_no: 0.0}

        for a, b in zip(seq[:-1], seq[1:]):
            seg_dist = dist_matrix.get((a, b), 1e9)
            seg_time = time_matrix.get((a, b), 1e9)
            seg_path = path_matrix.get((a, b), [])
            if seg_dist >= 1e8 or not seg_path:
                # 不可达路对：保留当前占位并在规则引擎中记为硬约束违规，避免伪造直连路径
                total_dist += 1e9
                total_time += 1e9
                continue
            # 拼接相邻配送点之间实际经过的路网中间节点（去掉重复起点 a）
            if len(seg_path) > 1:
                full_path.extend(seg_path[1:])
            total_dist += seg_dist
            total_time += seg_time
            if b != center_no:
                node_b = nodes_map[b]
                # 若早到于最早允许时间窗，需等待至 earliest_minute 才能开始卸货
                if total_time < node_b.earliest_minute:
                    total_time = float(node_b.earliest_minute)
                arrival_times[b] = round(total_time, 2)
                # 加上该站点的卸货/服务耗时，作为离开时间
                total_time += node_b.service_min

        routes.append(
            VehicleRouteResult(
                vehicle_id=vehicle.vehicle_id,
                stop_sequence=seq,
                full_path=full_path,
                total_load=round(load, 2),
                total_distance=round(total_dist, 3),
                total_time_min=round(total_time, 2),
                arrival_times=arrival_times,
            )
        )

    # ---------- 第 3 步：汇总全局指标并叠加规则推理引擎惩罚分 ----------
    total_distance = round(sum(r.total_distance for r in routes), 3)
    total_time_min = round(sum(r.total_time_min for r in routes), 2)
    report = rule_engine.evaluate(routes, nodes_map, vehicles_map, dist_matrix=dist_matrix)
    fitness_cost = total_distance + 0.2 * total_time_min + report.total_penalty
    return fitness_cost, total_distance, total_time_min, routes


def solve_greedy(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
) -> Tuple[List[str], List[float]]:
    """
    贪心启发式基线算法（Greedy Baseline）：
        从配送中心出发，每一步从未访问站点中挑选 `距离 - 优先级 * 1.5` 最小的下一站。
        特点：速度快（O(N^2)），但容易陷入局部最优；常用于：
        1) 与 GA / SA 做优化效果对比基线；
        2) 为 GA 初始种群和 SA 初始解提供高质量的“热启动种子”。
    """
    unvisited = set(delivery_nos)
    order: List[str] = []
    cur = center_no
    while unvisited:
        nxt = min(
            unvisited,
            key=lambda s: (dist_matrix.get((cur, s), 1e9) - nodes_map[s].priority * 1.5),
        )
        order.append(nxt)
        unvisited.remove(nxt)
        cur = nxt
    cost, _, _, _ = decode_and_evaluate(
        order, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )
    return order, [round(cost, 2)]


def solve_ga(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    generations: int = 60,
    pop_size: int = 24,
) -> Tuple[List[str], List[float]]:
    """
    遗传算法（Genetic Algorithm, GA）完整执行流程：

        [Step 1] 边界检查   ：站点数 <= 1 时无需进化，直接返回。
        [Step 2] 初始化种群 ：随机生成 pop_size 条染色体（站点排列），并用 1 条贪心解替换第 0 号个体，
                              实现“随机多样性 + 贪心热启动”的混合初始化。
        [Step 3] 适应度评估 ：调用 decode_and_evaluate 计算每个个体的综合代价 fitness_cost（越小越优），
                              按代价升序排序并更新全局历史最优解，同时记录本代最优值写入收敛曲线 history。
        [Step 4] 精英选择   ：直接保留前 25%（至少 2 个）最优个体作为精英（Elitism）进入下一代，
                              确保种群最优质量单调不退化，并作为父代繁殖池。
        [Step 5] 顺序交叉 OX：从精英池随机抽取双亲 (p1, p2)，随机切取区间 [a, b] 从 p1 原位继承，
                              其余空位按 p2 中基因的相对出现顺序依次填入（保证排列不重复、不缺失）。
        [Step 6] 交换变异   ：以 25% 概率随机挑选两个基因位互换（Swap Mutation），维持种群多样性、
                              避免过早收敛，循环迭代 generations 代后返回全局最优排列与收敛历史。
    """
    # [Step 1] 边界情况：0 个或 1 个配送点直接评估返回
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )
        return delivery_nos, [round(cost, 2)]

    # [Step 2] 初始化种群（固定随机种子 42 保证同场景结果可复现）
    rng = random.Random(42)
    population = [rng.sample(delivery_nos, len(delivery_nos)) for _ in range(pop_size)]
    # 注入一条贪心解作为优质种子，加速前期收敛
    greedy_seed, _ = solve_greedy(
        delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )
    population[0] = greedy_seed

    def eval_cost(ind: List[str]) -> float:
        """适应度评估封装：返回个体综合代价（路程 + 0.2*耗时 + 规则罚分），越小越优。"""
        return decode_and_evaluate(
            ind, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )[0]

    history: List[float] = []
    best_ind = population[0]
    best_cost = eval_cost(best_ind)

    # 主进化循环：共迭代 generations 代
    for _ in range(generations):
        # [Step 3] 计算全种群适应度并按代价从小到大排序
        scored = [(eval_cost(ind), ind) for ind in population]
        scored.sort(key=lambda x: x[0])

        # 更新全局最优解并记录收敛历史（供前端绘制 GA 收敛折线图）
        if scored[0][0] < best_cost:
            best_cost, best_ind = scored[0][0], list(scored[0][1])
        history.append(round(best_cost, 2))

        # [Step 4] 精英保留策略（Elitism）：直接保留排名前 1/4（最少 2 个）的优秀个体
        elites = [list(x[1]) for x in scored[: max(2, pop_size // 4)]]
        new_pop = list(elites)

        # 通过交叉 + 变异繁衍剩余个体，填满下一代种群至 pop_size
        while len(new_pop) < pop_size:
            p1, p2 = rng.sample(elites, 2) if len(elites) >= 2 else (elites[0], elites[0])

            # [Step 5] 顺序交叉（Order Crossover, OX）：专门针对排列编码，避免产生重复站点
            a, b = sorted(rng.sample(range(len(delivery_nos)), 2))
            child = [None] * len(delivery_nos)
            # 5.1 原位复制父代 p1 的片段 [a..b]
            child[a : b + 1] = p1[a : b + 1]
            # 5.2 按父代 p2 的顺序提取未出现在子代中的剩余站点
            fill = [g for g in p2 if g not in child]
            # 5.3 依次填充到子代的空位中
            f_idx = 0
            for i in range(len(child)):
                if child[i] is None:
                    child[i] = fill[f_idx]
                    f_idx += 1

            # [Step 6] 交换变异（Swap Mutation）：以 25% 概率随机互换两个位置，防止早熟收敛
            if rng.random() < 0.25:
                i, j = rng.sample(range(len(child)), 2)
                child[i], child[j] = child[j], child[i]

            new_pop.append(child)

        # 种群迭代更替
        population = new_pop

    return best_ind, history


def solve_sa(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    iterations: int = 200,
) -> Tuple[List[str], List[float]]:
    """
    模拟退火算法（Simulated Annealing, SA）完整执行流程：

        灵感来源：金属高温退火冷却至最低能量晶格状态。
        与遗传算法维护“一个种群”不同，模拟退火在搜索空间中维护“单个当前解 cur”，
        通过在高温阶段概率性接收较差解来跳出局部极小值，低温阶段逐步收敛到全局近优解。

        [Step 1] 边界检查     ：站点数 <= 1 时直接返回。
        [Step 2] 初始化参数   ：以贪心解作为初始当前解 cur，设定初始温度 T0 = 100.0、
                                指数降温系数 alpha = 0.97，同步初始化全局最优解 best。
        [Step 3] 邻域扰动     ：随机挑选排列中的两个位置 (i, j) 互换（2-swap），产生候选解 cand。
        [Step 4] 计算能量差   ：delta = E(cand) - E(cur)（即候选解代价减去当前解代价）。
        [Step 5] Metropolis 准则：
                                - 若 delta < 0（候选解更优）：100% 接收新解；
                                - 若 delta >= 0（候选解更差）：以概率 P = exp(-delta / T) 接收。
                                  温度 T 越高，exp(-delta / T) 越接近 1，越敢于跳出局部最优；
                                  温度 T 越低，接收差解的概率趋近于 0，转为局部精细寻优。
        [Step 6] 降温与记录   ：按指数退火公式 T = T * 0.97 降温，并记录每轮全局最优值 best_cost。
    """
    # [Step 1] 边界情况处理
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )
        return delivery_nos, [round(cost, 2)]

    # [Step 2] 热启动初始解与退火温度参数初始化
    rng = random.Random(42)
    cur, _ = solve_greedy(
        delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )
    cur_cost = decode_and_evaluate(
        cur, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )[0]
    best, best_cost = list(cur), cur_cost

    temp = 100.0       # 初始温度 T0
    cooling = 0.97     # 指数降温系数 alpha（每轮 T <- 0.97 * T）
    history: List[float] = []

    # 主退火循环：共执行 iterations 次邻域采样与降温
    for _ in range(iterations):
        # [Step 3] 邻域扰动（2-swap）：复制当前解并随机交换两个配送点的顺序
        cand = list(cur)
        i, j = rng.sample(range(len(cand)), 2)
        cand[i], cand[j] = cand[j], cand[i]

        # [Step 4] 评估候选解能量（综合代价）并计算能量差 delta
        cand_cost = decode_and_evaluate(
            cand, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )[0]
        delta = cand_cost - cur_cost

        # [Step 5] Metropolis 接收准则：更优直接接收，较差按 Boltzmann 概率 exp(-delta / T) 接收
        if delta < 0 or rng.random() < math.exp(-delta / max(temp, 1e-6)):
            cur, cur_cost = cand, cand_cost
            # 只有比“历史全局最优”更好时才刷新 best（防止接收差解后丢掉已找到的好解）
            if cur_cost < best_cost:
                best, best_cost = list(cur), cur_cost

        # [Step 6] 指数降温并记录收敛历史
        temp *= cooling
        history.append(round(best_cost, 2))

    return best, history
