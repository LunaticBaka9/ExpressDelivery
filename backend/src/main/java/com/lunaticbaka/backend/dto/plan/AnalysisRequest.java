package com.lunaticbaka.backend.dto.plan;

public record AnalysisRequest(DeliveryPlanRequest plan, String start, String end,
                              int generations, int iterations) {}
