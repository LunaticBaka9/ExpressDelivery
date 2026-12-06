package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.mapper.DistributionCenterMapper;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DistributionCenterServiceImpl implements DistributionCenterService {

    private final DistributionCenterMapper distributionCenterMapper;
    private final JsonFileStorageService fileStorageService;

    @Override
    public List<DistributionCenter> list() {
        return distributionCenterMapper.selectList(null);
    }

    @Override
    public DistributionCenter getById(Long id) {
        return distributionCenterMapper.selectById(id);
    }

    @Override
    public List<DistributionCenter> listActive() {
        return distributionCenterMapper.selectList(
                new LambdaQueryWrapper<DistributionCenter>().eq(DistributionCenter::getStatus, 1));
    }

    @Override
    public boolean save(DistributionCenter center) {
        boolean ok = distributionCenterMapper.insert(center) > 0;
        if (ok) {
            fileStorageService.saveCenters(list());
        }
        return ok;
    }

    @Override
    public boolean updateById(DistributionCenter center) {
        boolean ok = distributionCenterMapper.updateById(center) > 0;
        if (ok) {
            fileStorageService.saveCenters(list());
        }
        return ok;
    }

    @Override
    public boolean removeById(Long id) {
        boolean ok = distributionCenterMapper.deleteById(id) > 0;
        if (ok) {
            fileStorageService.saveCenters(list());
        }
        return ok;
    }
}
