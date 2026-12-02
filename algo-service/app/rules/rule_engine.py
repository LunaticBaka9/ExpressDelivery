from typing import Dict, List
from app.schemas import (
    NodeDTO,
    RuleValidationReport,
    RuleViolation,
    VehicleDTO,
    VehicleRouteResult,
)


class RuleEngine:
    """任务3：知识表示与推理 —— 产生式规则校验载重、时间窗与高优先级约束"""

    HARD_LOAD_PENALTY = 500.0
    HARD_TIME_WINDOW_PENALTY = 300.0
    SOFT_PRIORITY_PENALTY = 40.0

    def evaluate(
        self,
        routes: List[VehicleRouteResult],
        nodes_map: Dict[str, NodeDTO],
        vehicles_map: Dict[str, VehicleDTO],
    ) -> RuleValidationReport:
        violations: List[RuleViolation] = []

        for route in routes:
            vehicle = vehicles_map.get(route.vehicle_id)
            if vehicle and route.total_load > vehicle.max_load + 1e-6:
                over = round(route.total_load - vehicle.max_load, 2)
                violations.append(
                    RuleViolation(
                        rule_name="CAPACITY_LIMIT",
                        severity="HARD",
                        vehicle_id=route.vehicle_id,
                        message=f"车辆 {route.vehicle_id} 载重 {route.total_load:.1f}kg 超出上限 {vehicle.max_load:.1f}kg（超载 {over}kg）",
                        penalty=self.HARD_LOAD_PENALTY + over * 10.0,
                    )
                )

            # 检查时间窗约束与优先级顺序
            seen_low_priority = False
            for site_no in route.stop_sequence:
                node = nodes_map.get(site_no)
                if not node or node.site_type == "CENTER":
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
            else f"存在 {hard_count} 项硬约束违规（共 {len(violations)} 项告警），需调整车辆或放宽时限。"
        )
        return RuleValidationReport(
            feasible=feasible,
            total_penalty=total_penalty,
            violations=violations,
            summary=summary,
        )
