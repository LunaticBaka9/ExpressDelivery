"""
任务 3：知识表示与推理模块（rules/rule_engine.py）

核心思想（产生式规则系统 IF-THEN）：
    将快递业务约束显式建模为可解释的规则集合，分为两类：
    1. 硬约束（HARD，违反则方案不可行 feasible=False，施加重惩罚）：
       - 规则 R1 [CAPACITY_LIMIT]  ：IF 车辆总载重 > 车辆最大载重 THEN 触发超载违规，惩罚 = 500 + 超载量 * 10
       - 规则 R2 [TIME_WINDOW_LATE]：IF 站点预计到达时间 > 最晚时间窗 THEN 触发超时违规，惩罚 = 300 + 超时分钟 * 5
    2. 软约束（SOFT，允许存在但拉高代价，引导优化器改进排序）：
       - 规则 R3 [PRIORITY_ORDER]  ：IF 加急站点(priority>=3)排在普通站点(priority==1)之后 THEN 惩罚 40

双重作用：
    - 优化过程中：RuleEngine 计算出的 total_penalty 直接叠加到 GA/SA 的适应度代价函数，
      让优化算法“天然倾向于”生成不超载、不超时且加急优先的合法路线；
    - 规划完成后：输出结构化的违规明细列表与自然语言摘要，供前端展示与答辩可解释性证明。
"""

from typing import Dict, List
from app.schemas import (
    NodeDTO,
    RuleValidationReport,
    RuleViolation,
    VehicleDTO,
    VehicleRouteResult,
)


class RuleEngine:
    """配送约束产生式规则推理引擎"""

    # 惩罚基准权重：硬约束惩罚远大于路程与软约束，迫使 GA/SA 优先消除不可行解
    HARD_LOAD_PENALTY = 500.0
    HARD_TIME_WINDOW_PENALTY = 300.0
    SOFT_PRIORITY_PENALTY = 40.0

    def evaluate(
        self,
        routes: List[VehicleRouteResult],
        nodes_map: Dict[str, NodeDTO],
        vehicles_map: Dict[str, VehicleDTO],
    ) -> RuleValidationReport:
        """对一组多车配送路线逐条执行规则推理，返回合规报告与总惩罚分。"""
        violations: List[RuleViolation] = []

        for route in routes:
            # ---------- 规则 R1：车辆最大载重硬约束 ----------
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

            # ---------- 规则 R2（最晚时间窗）与 R3（加急优先级顺序） ----------
            seen_low_priority = False
            for site_no in route.stop_sequence:
                node = nodes_map.get(site_no)
                # 跳过配送中心起终点本身
                if not node or node.site_type == "CENTER":
                    continue

                # 规则 R2：到达时间超过最晚允许时间窗（硬约束）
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

                # 规则 R3：若前面已先送了普通件(priority=1)，后面才送加急件(priority>=3)，记一次软约束违约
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
