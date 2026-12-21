package com.lunaticbaka.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.entity.RoadEdge;
import com.lunaticbaka.backend.mapper.RoadEdgeMapper;
import com.lunaticbaka.backend.service.RoadEdgeService;
import com.lunaticbaka.backend.service.RoadOperationHistoryService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RoadEdgeServiceImpl implements RoadEdgeService {

    private final RoadEdgeMapper roadEdgeMapper;
    private final JsonFileStorageService fileStorageService;
    private final RoadOperationHistoryService roadOperationHistoryService;

    @Override
    public List<RoadEdge> list() {
        return roadEdgeMapper.selectList(null);
    }

    @Override
    public RoadEdge getById(Long id) {
        return roadEdgeMapper.selectById(id);
    }

    @Override
    public List<RoadEdge> listByCenterId(Long centerId) {
        return roadEdgeMapper.selectList(new LambdaQueryWrapper<RoadEdge>().eq(RoadEdge::getCenterId, centerId));
    }

    @Override
    public boolean save(RoadEdge roadEdge) {
        normalizeAndValidate(roadEdge, null);
        boolean ok = roadEdgeMapper.insert(roadEdge) > 0;
        if (ok) {
            syncRoadsFile();
        }
        return ok;
    }

    @Override
    public boolean updateById(RoadEdge roadEdge) {
        if (roadEdge.getId() == null || roadEdgeMapper.selectById(roadEdge.getId()) == null) {
            return false;
        }
        normalizeAndValidate(roadEdge, roadEdge.getId());
        boolean ok = roadEdgeMapper.updateById(roadEdge) > 0;
        if (ok) {
            syncRoadsFile();
        }
        return ok;
    }

    @Override
    public RoadEdge updateStatus(Long id, Integer status) {
        RoadEdge existing = roadEdgeMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "路段不存在");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(400, "道路通车状态必须为 1（通车）或 0（封路）");
        }
        // 【栈的应用】记录变更前后状态入栈，支持后续撤销最近一次封路/通车操作
        Integer previousStatus = existing.getStatus();
        existing.setStatus(status);
        existing.setUpdateTime(LocalDateTime.now());
        roadEdgeMapper.updateById(existing);
        syncRoadsFile();
        roadOperationHistoryService.recordStatusChange(existing, previousStatus, status, "ADMIN");
        return existing;
    }

    @Override
    public boolean removeById(Long id) {
        boolean ok = roadEdgeMapper.deleteById(id) > 0;
        if (ok) {
            syncRoadsFile();
        }
        return ok;
    }

    private void normalizeAndValidate(RoadEdge roadEdge, Long excludeId) {
        String a = roadEdge.getFromSiteNo() == null ? "" : roadEdge.getFromSiteNo().trim();
        String b = roadEdge.getToSiteNo() == null ? "" : roadEdge.getToSiteNo().trim();
        if (a.isBlank() || b.isBlank()) {
            throw new BusinessException(400, "路段两端站点编号不能为空");
        }
        if (a.equals(b)) {
            throw new BusinessException(400, "无向道路的起点与终点不能相同");
        }
        // 无向边统一按字典序规范化端点，确保 {A, B} 与 {B, A} 等价唯一
        if (a.compareTo(b) > 0) {
            roadEdge.setFromSiteNo(b);
            roadEdge.setToSiteNo(a);
        } else {
            roadEdge.setFromSiteNo(a);
            roadEdge.setToSiteNo(b);
        }

        if (roadEdge.getDistance() == null || roadEdge.getDistance() <= 0) {
            throw new BusinessException(400, "路段距离必须大于 0");
        }
        if (roadEdge.getBaseTimeMin() == null || roadEdge.getBaseTimeMin() <= 0) {
            roadEdge.setBaseTimeMin(Math.round((roadEdge.getDistance() / 0.5) * 100.0) / 100.0);
        }
        if (roadEdge.getStatus() == null) {
            roadEdge.setStatus(1);
        }
        if (roadEdge.getStatus() != 0 && roadEdge.getStatus() != 1) {
            throw new BusinessException(400, "道路通车状态只能是 1（通车）或 0（封路）");
        }
        if (roadEdge.getRoadLevel() == null || roadEdge.getRoadLevel().isBlank()) {
            roadEdge.setRoadLevel("NORMAL");
        }
        if (roadEdge.getTrafficFactor() == null || roadEdge.getTrafficFactor() <= 0) {
            roadEdge.setTrafficFactor(1.0);
        }

        List<RoadEdge> sameCenterEdges = roadEdge.getCenterId() != null
                ? listByCenterId(roadEdge.getCenterId())
                : list();
        for (RoadEdge item : sameCenterEdges) {
            if (excludeId != null && Objects.equals(item.getId(), excludeId)) {
                continue;
            }
            if (Objects.equals(item.getFromSiteNo(), roadEdge.getFromSiteNo())
                    && Objects.equals(item.getToSiteNo(), roadEdge.getToSiteNo())) {
                throw new BusinessException(409, "无向道路已存在: " + roadEdge.getFromSiteNo() + " <-> " + roadEdge.getToSiteNo());
            }
        }
    }

    private void syncRoadsFile() {
        try {
            fileStorageService.saveRoads(roadEdgeMapper.selectList(null));
        } catch (Exception ignored) {
            // 文件同步失败不影响数据库主流程
        }
    }
}
