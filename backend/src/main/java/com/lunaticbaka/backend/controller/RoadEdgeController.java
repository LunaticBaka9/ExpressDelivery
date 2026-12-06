package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.entity.RoadEdge;
import com.lunaticbaka.backend.service.RoadEdgeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/roads")
@RequiredArgsConstructor
public class RoadEdgeController {

    private final RoadEdgeService roadEdgeService;

    @GetMapping
    @RequireRoles
    public Result<List<RoadEdge>> list(@RequestParam(required = false) Long centerId) {
        if (centerId != null) {
            return Result.success(roadEdgeService.listByCenterId(centerId));
        }
        return Result.success(roadEdgeService.list());
    }

    @GetMapping("/{id}")
    @RequireRoles
    public Result<RoadEdge> getById(@PathVariable Long id) {
        RoadEdge road = roadEdgeService.getById(id);
        return road != null ? Result.success(road) : Result.error(404, "路段不存在");
    }

    @PostMapping
    @RequireRoles({RoleConstants.ADMIN})
    public Result<RoadEdge> create(@Valid @RequestBody RoadEdge roadEdge) {
        LocalDateTime now = LocalDateTime.now();
        roadEdge.setId(null);
        roadEdge.setCreateTime(now);
        roadEdge.setUpdateTime(now);
        roadEdgeService.save(roadEdge);
        return Result.success(roadEdge);
    }

    @PutMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<RoadEdge> update(@PathVariable Long id, @RequestBody RoadEdge roadEdge) {
        roadEdge.setId(id);
        roadEdge.setUpdateTime(LocalDateTime.now());
        boolean updated = roadEdgeService.updateById(roadEdge);
        return updated ? Result.success(roadEdgeService.getById(id)) : Result.error(404, "路段不存在或更新失败");
    }

    @RequestMapping(value = "/{id}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @RequireRoles({RoleConstants.ADMIN})
    public Result<RoadEdge> updateStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Integer status = body != null ? body.get("status") : null;
        return Result.success(roadEdgeService.updateStatus(id, status));
    }

    @DeleteMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        boolean removed = roadEdgeService.removeById(id);
        return removed ? Result.success() : Result.error(404, "路段不存在");
    }
}
