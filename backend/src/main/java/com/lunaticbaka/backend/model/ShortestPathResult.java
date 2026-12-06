package com.lunaticbaka.backend.model;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class ShortestPathResult {
    private final boolean reachable;
    private final List<Integer> nodeIndices;
    private final List<String> siteNos;
    private final double totalDistance;
    private final double totalTimeMin;

    public ShortestPathResult(boolean reachable, List<Integer> nodeIndices, List<String> siteNos, int totalWeight) {
        this.reachable = reachable;
        this.nodeIndices = nodeIndices;
        this.siteNos = siteNos;
        this.totalDistance = totalWeight;
        this.totalTimeMin = totalWeight;
    }
}
