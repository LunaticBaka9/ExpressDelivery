"""
任务 3：知识表示与推理模块（rules/rule_engine.py）

核心思想（产生式规则系统 IF-THEN）：
    将快递业务与路网通车约束显式建模为可解释的规则集合，分为两类：
    1. 硬约束（HARD，违反则方案不可行 feasible=False，施加重惩罚）：
       - 规则 R0 [ROUTE_UNREACHABLE] ：IF 相邻停靠站点间在无向路网中不可达（封路或断连） THEN 触发不可达违规，惩罚 = 1000
       - 规则 R1 [CAPACITY_LIMIT]    ：IF 车辆总载重 > 车辆最大载重 THEN 触发超载违规，惩罚 = 500 + 超载量 * 10
       - 规则 R2 [TIME_WINDOW_LATE]  ：IF 站点预计到达时间 > 最晚时间窗 THEN 触发超时违规，惩罚 = 300 + 超时分钟 * 5
    2. 软约束（SOFT，允许存在但拉高代价，引导优化器改进排序）：
       - 规则 R3 [PRIORITY_ORDER]    ：IF 加急站点(priority>=3)排在普通站点(priority==1)之后 THEN 惩罚 40
"""

from typing import Dict, List, Optional, Tuple
from app.schemas import (
    NodeDTO,
    RuleValidationReport,
    RuleViolation,
    VehicleDTO,
    VehicleRouteResult,
)

UNREACHABLE_THRESHOLD = 1e8


class RuleEngine:
    """配送约束产生式规则推理引擎"""

    HARD_UNREACHABLE_PENALTY = 1000.0
    HARD_LOAD_PENALTY = 500.0
    HARD_TIME_WINDOW_PENALTY = 300.0
    SOFT_PRIORITY_PENALTY = 40.0

    def evaluate(
        self,
        routes: List[VehicleRouteResult],
        nodes_map: Dict[str, NodeDTO],
        vehicles_map: Optional[Dict[str, VehicleDTO]] = None,
        dist_matrix: Optional[Dict[Tuple[str, str], float]] = None,
        default_max_load: float = 100.0,
    ) -> RuleValidationReport:
        """对一组配送路线逐条执行规则推理，返回合规报告与总惩罚分。"""
        violations: List[RuleViolation] = []
        v_map = vehicles_map or {}

        for route in routes:
            # ---------- 规则 R0：路网通车与连通性硬约束 ----------
            if dist_matrix is not None:
                for a, b in zip(route.stop_sequence[:-1], route.stop_sequence[1:]):
                    if dist_matrix.get((a, b), UNREACHABLE_THRESHOLD) >= UNREACHABLE_THRESHOLD:
                        violations.append(
                            RuleViolation(
                                rule_name="ROUTE_UNREACHABLE",
                                severity="HARD",
                                vehicle_id=route.vehicle_id,
                                site_no=b,
                                message=f"车辆 {route.vehicle_id} 路段 {a} -> {b} 因封路或路网未连通而不可达",
                                penalty=self.HARD_UNREACHABLE_PENALTY,
                            )
                        )

            # ---------- 规则 R1：车辆最大载重硬约束 ----------
            vehicle = v_map.get(route.vehicle_id)
            max_load = vehicle.max_load if vehicle is not None else default_max_load
            if max_load > 0 and route.total_load > max_load + 1e-6:
                over = round(route.total_load - max_load, 2)
                violations.append(
                    RuleViolation(
                        rule_name="CAPACITY_LIMIT",
                        severity="HARD",
                        vehicle_id=route.vehicle_id,
                        message=f"车辆 {route.vehicle_id} 载重 {route.total_load:.1f}kg 超出上限 {max_load:.1f}kg（超载 {over}kg）",
                        penalty=self.HARD_LOAD_PENALTY + over * 10.0,
                    )
                )

            # ---------- 规则 R2（最晚时间窗）与 R3（加急优先级顺序） ----------
            seen_low_priority = False
            for site_no in route.stop_sequence:
                node = nodes_map.get(site_no)
                if not node or node.site_type == "CENTER" or node.demand <= 0:
                    continue

                arr_time = route.arrival_times.get(site_no, 0.0)
                if arr_time > node.latest_minute:
                    late = round(arr_time - node.latest_minute, 1)
                    violations.append(
                        RuleViolation(
                            rule_name="TIME_WINDOW_LATE",
                            severity="HARD",
                            vehicle_id=route.vehicle_id,
                            site_no=site_no,
                            message=f"站点 {site_no} 预计到达 {arr_time:.1f}min，超出最晚时限 {node.latest_minute}min（超时 {late}min）",
                            penalty=self.HARD_TIME_WINDOW_PENALTY + late * 5.0,
                        )
                    )

                if node.priority == 1:
                    seen_low_priority = True
                elif node.priority >= 3 and seen_low_priority:
                    violations.append(
                        RuleViolation(
                            rule_name="PRIORITY_ORDER",
                            severity="SOFT",
                            vehicle_id=route.vehicle_id,
                            site_no=site_no,
                            message=f"加急站点 {site_no}（优先级 {node.priority}）排在普通站点之后配送",
                            penalty=self.SOFT_PRIORITY_PENALTY,
                        )
                    )

        total_penalty = round(sum(v.penalty for v in violations), 2)
        hard_count = sum(1 for v in violations if v.severity == "HARD")
        feasible = hard_count == 0
        summary = (
            "所有硬约束均满足，方案可行。"
            if feasible
            else f"存在 {hard_count} 项硬约束违规（共 {len(violations)} 项告警），需检查道路通车状态、车辆运力或放宽时限。"
        )
        return RuleValidationReport(
            feasible=feasible,
            total_penalty=total_penalty,
            violations=violations,
            summary=summary,
        )
