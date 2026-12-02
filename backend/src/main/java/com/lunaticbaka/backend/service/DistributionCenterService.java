package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.DistributionCenter;

import java.util.List;

public interface DistributionCenterService {
    List<DistributionCenter> list();

    DistributionCenter getById(Long id);

    List<DistributionCenter> listActive();

    boolean save(DistributionCenter center);

    boolean updateById(DistributionCenter center);

    boolean removeById(Long id);
}
