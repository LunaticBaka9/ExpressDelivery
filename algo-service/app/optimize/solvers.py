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
    """将配送点排列按车辆载重切分为多车路线，并结合规则引擎计算综合代价"""
    routes: List[VehicleRouteResult] = []
    vehicles_map = {v.vehicle_id: v for v in vehicles}
    idx = 0
    n = len(order)

    for v_idx, vehicle in enumerate(vehicles):
        stops: List[str] = []
        load = 0.0
        while idx < n:
            site_no = order[idx]
            w = nodes_map[site_no].weight
            is_last_vehicle = v_idx == len(vehicles) - 1
            if stops and (load + w > vehicle.max_load) and not is_last_vehicle:
                break
            stops.append(site_no)
            load += w
            idx += 1

        if not stops:
            continue

        seq = [center_no] + stops + [center_no]
        full_path: List[str] = [center_no]
        total_dist = 0.0
        total_time = 0.0
        arrival_times: Dict[str, float] = {center_no: 0.0}

        for a, b in zip(seq[:-1], seq[1:]):
            seg_dist = dist_matrix.get((a, b), 1e9)
            seg_time = time_matrix.get((a, b), 1e9)
            seg_path = path_matrix.get((a, b), [a, b])
            if len(seg_path) > 1:
                full_path.extend(seg_path[1:])
            total_dist += seg_dist
            total_time += seg_time
            if b != center_no:
                node_b = nodes_map[b]
                if total_time < node_b.earliest_minute:
                    total_time = float(node_b.earliest_minute)
                arrival_times[b] = round(total_time, 2)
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

    total_distance = round(sum(r.total_distance for r in routes), 3)
    total_time_min = round(sum(r.total_time_min for r in routes), 2)
    report = rule_engine.evaluate(routes, nodes_map, vehicles_map)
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
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )
        return delivery_nos, [round(cost, 2)]

    rng = random.Random(42)
    population = [rng.sample(delivery_nos, len(delivery_nos)) for _ in range(pop_size)]
    greedy_seed, _ = solve_greedy(
        delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )
    population[0] = greedy_seed

    def eval_cost(ind: List[str]) -> float:
        return decode_and_evaluate(
            ind, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )[0]

    history: List[float] = []
    best_ind = population[0]
    best_cost = eval_cost(best_ind)

    for _ in range(generations):
        scored = [(eval_cost(ind), ind) for ind in population]
        scored.sort(key=lambda x: x[0])
        if scored[0][0] < best_cost:
            best_cost, best_ind = scored[0][0], list(scored[0][1])
        history.append(round(best_cost, 2))

        elites = [list(x[1]) for x in scored[: max(2, pop_size // 4)]]
        new_pop = list(elites)
        while len(new_pop) < pop_size:
            p1, p2 = rng.sample(elites, 2) if len(elites) >= 2 else (elites[0], elites[0])
            # Order Crossover (OX)
            a, b = sorted(rng.sample(range(len(delivery_nos)), 2))
            child = [None] * len(delivery_nos)
            child[a : b + 1] = p1[a : b + 1]
            fill = [g for g in p2 if g not in child]
            f_idx = 0
            for i in range(len(child)):
                if child[i] is None:
                    child[i] = fill[f_idx]
                    f_idx += 1
            if rng.random() < 0.25:
                i, j = rng.sample(range(len(child)), 2)
                child[i], child[j] = child[j], child[i]
            new_pop.append(child)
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
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )
        return delivery_nos, [round(cost, 2)]

    rng = random.Random(42)
    cur, _ = solve_greedy(
        delivery_nos, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )
    cur_cost = decode_and_evaluate(
        cur, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
    )[0]
    best, best_cost = list(cur), cur_cost
    temp = 100.0
    cooling = 0.97
    history: List[float] = []

    for _ in range(iterations):
        cand = list(cur)
        i, j = rng.sample(range(len(cand)), 2)
        cand[i], cand[j] = cand[j], cand[i]
        cand_cost = decode_and_evaluate(
            cand, center_no, nodes_map, vehicles, dist_matrix, time_matrix, path_matrix, rule_engine
        )[0]
        delta = cand_cost - cur_cost
        if delta < 0 or rng.random() < math.exp(-delta / max(temp, 1e-6)):
            cur, cur_cost = cand, cand_cost
            if cur_cost < best_cost:
                best, best_cost = list(cur), cur_cost
        temp *= cooling
        history.append(round(best_cost, 2))

    return best, history
