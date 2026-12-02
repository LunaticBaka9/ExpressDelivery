package com.lunaticbaka.backend.model;

import lombok.Data;

import java.util.List;

@Data
public class ShortestPathResult {
    private final boolean reachable;
    private final List<Integer> nodeIndices;
    private final List<String> siteNos;
    private final int totalWeight;
}
