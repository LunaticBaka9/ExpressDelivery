package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.dto.plan.PlanEdgeDto;
import com.lunaticbaka.backend.dto.plan.PlanNodeDto;
import com.lunaticbaka.backend.service.NetworkReachabilityService;
import com.lunaticbaka.backend.service.PlanOrchestrationService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 路网可达性体检接口（后端本地 BFS，不依赖算法微服务，作为规划前置校验）
 */
@RestController
@RequestMapping("/api/network")
@RequiredArgsConstructor
public class NetworkController {

    private final NetworkReachabilityService networkReachabilityService;
    private final PlanOrchestrationService planOrchestrationService;

    @Data
    public static class ReachabilityRequest {
        private String centerNo;
        private List<PlanNodeDto> nodes;
        private List<PlanEdgeDto> edges;
    }

    @PostMapping("/reachability")
    @RequireRoles
    public Result<Map<String, Object>> reachability(@RequestBody ReachabilityRequest request) {
        List<PlanEdgeDto> normalized = planOrchestrationService.normalizeUndirectedEdges(request.getEdges());
        return Result.success(networkReachabilityService.inspectReachability(
                request.getCenterNo(), request.getNodes(), normalized));
    }
}
