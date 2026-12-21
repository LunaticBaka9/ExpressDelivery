package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.datastructure.OperationUndoStack;
import com.lunaticbaka.backend.entity.RoadEdge;
import com.lunaticbaka.backend.mapper.RoadEdgeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 路网通车状态变更历史服务（【数据结构：栈 LIFO】的实际业务应用）
 *
 * <p>业务背景：管理员在调度前会手动封路（清障、施工）或恢复通车；
 * 由于操作可能误触，系统需支持“撤销最近一次封路/通车操作”。
 * 这里使用自定义 {@link OperationUndoStack} 顺序栈记录每次状态变更前的原状态，
 * 撤销时从栈顶弹出最近一条记录并回滚，天然满足 LIFO（后进先出）语义。
 */
@Service
@RequiredArgsConstructor
public class RoadOperationHistoryService {

    /** 状态变更记录：记录变更前后状态，用于精确回滚 */
    public record RoadStatusChange(
            Long roadId,
            String fromSiteNo,
            String toSiteNo,
            int previousStatus,
            int newStatus,
            String operator,
            LocalDateTime changedAt
    ) {
    }

    private final OperationUndoStack<RoadStatusChange> undoStack = new OperationUndoStack<>(16, 100);
    /** 直接依赖 Mapper 而非 RoadEdgeService，避免 Service 循环依赖 */
    private final RoadEdgeMapper roadEdgeMapper;

    /** 记录一次通车状态变更（入栈） */
    public void recordStatusChange(RoadEdge edge, int previousStatus, int newStatus, String operator) {
        undoStack.push(new RoadStatusChange(
                edge.getId(),
                edge.getFromSiteNo(),
                edge.getToSiteNo(),
                previousStatus,
                newStatus,
                operator == null || operator.isBlank() ? "ADMIN" : operator,
                LocalDateTime.now()
        ));
    }

    /**
     * 撤销最近一次状态变更（出栈并回滚数据库状态）。
     *
     * @return 被撤销的变更记录
     */
    public RoadStatusChange undoLast() {
        RoadStatusChange change = undoStack.pop();
        RoadEdge edge = roadEdgeMapper.selectById(change.roadId());
        if (edge == null) {
            throw new com.lunaticbaka.backend.common.BusinessException(404, "待撤销的路段已不存在");
        }
        edge.setStatus(change.previousStatus());
        edge.setUpdateTime(LocalDateTime.now());
        roadEdgeMapper.updateById(edge);
        return change;
    }

    /** 查看栈顶待撤销记录（不出栈） */
    public RoadStatusChange peekLast() {
        return undoStack.peek();
    }

    /** 查看历史记录（栈顶 -> 栈底，最近操作优先） */
    public List<RoadStatusChange> listHistory() {
        return undoStack.toListTopToBottom();
    }

    /** 数据结构运行指标（供前端与答辩演示） */
    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>(undoStack.inspectMetrics());
        metrics.put("pendingUndoCount", undoStack.size());
        return metrics;
    }
}
