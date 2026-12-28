package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.dto.plan.ConnectivityCheckRequest;
import com.lunaticbaka.backend.dto.plan.DeliveryPlanRequest;
import com.lunaticbaka.backend.dto.plan.AnalysisRequest;
import com.lunaticbaka.backend.dto.plan.PathSearchRequest;
import com.lunaticbaka.backend.dto.plan.RouteAdjustRequest;
import com.lunaticbaka.backend.service.PlanOrchestrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/plan")
@RequiredArgsConstructor
public class PlanController {

    private final PlanOrchestrationService planOrchestrationService;

    @PostMapping("/search")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<Map<String, Object>> search(@RequestBody PathSearchRequest request) {
        return Result.success(planOrchestrationService.searchPath(request));
    }

    @PostMapping("/connectivity")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<Map<String, Object>> checkConnectivity(@RequestBody ConnectivityCheckRequest request) {
        return Result.success(planOrchestrationService.checkConnectivity(request));
    }

    @PostMapping("/run")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<Map<String, Object>> runPlan(@RequestBody DeliveryPlanRequest request) {
        return Result.success(planOrchestrationService.runPlan(request));
    }

    @PostMapping("/route/adjust")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<Map<String, Object>> adjustRoute(@RequestBody RouteAdjustRequest request) {
        return Result.success(planOrchestrationService.adjustRoute(request));
    }

    @PostMapping("/demo/{mode:ga|sa|compare|dijkstra}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<Map<String, Object>> analyze(@PathVariable String mode, @RequestBody AnalysisRequest input) {
        return Result.success(planOrchestrationService.analyze(mode, input));
    }

}
