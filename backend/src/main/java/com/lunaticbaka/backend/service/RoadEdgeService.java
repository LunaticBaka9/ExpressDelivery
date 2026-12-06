package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.RoadEdge;

import java.util.List;

public interface RoadEdgeService {
    List<RoadEdge> list();

    RoadEdge getById(Long id);

    List<RoadEdge> listByCenterId(Long centerId);

    boolean save(RoadEdge roadEdge);

    boolean updateById(RoadEdge roadEdge);

    RoadEdge updateStatus(Long id, Integer status);

    boolean removeById(Long id);
}
