package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.service.AlgoClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/plan")
@RequiredArgsConstructor
public class PlanController {

    private final AlgoClientService algoClientService;

    @PostMapping("/search")
    public Result<Map<String, Object>> search(@RequestBody Map<String, Object> requestBody) {
        return Result.success(algoClientService.searchPath(requestBody));
    }

    @PostMapping("/run")
    public Result<Map<String, Object>> runPlan(@RequestBody Map<String, Object> requestBody) {
        return Result.success(algoClientService.runPlan(requestBody));
    }
}
