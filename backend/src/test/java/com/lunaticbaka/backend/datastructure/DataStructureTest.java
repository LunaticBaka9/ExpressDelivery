package com.lunaticbaka.backend.datastructure;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 四大自定义核心数据结构单元测试（覆盖正常逻辑、扩容机制与非法边界情况）
 */
class DataStructureTest {

    @Test
    void testWeightedAdjacencyGraphConnectivityAndValidation() {
        WeightedAdjacencyGraph graph = new WeightedAdjacencyGraph();
        assertFalse(graph.isConnected());

        graph.addVertex("DC-01", "中心仓", "CENTER", 0, 0);
        graph.addVertex("M-01", "北区超市", "DELIVERY_POINT", 2, 3);
        graph.addVertex("M-02", "南区药房", "DELIVERY_POINT", 3, -1);
        graph.addVertex("M-03", "东城便利站", "DELIVERY_POINT", 6, 2);

        assertThrows(IllegalArgumentException.class,
                () -> graph.addVertex("DC-01", "重复中心", "CENTER", 0, 0));

        graph.addEdge("DC-01", "M-01", 4.0, 8.0, true);
        graph.addEdge("DC-01", "M-02", 3.0, 6.0, true);
        // M-03 尚未连边，应不连通且为孤立点
        assertFalse(graph.isConnected());
        assertEquals(List.of("M-03"), graph.findIsolatedVertices());
        assertEquals(List.of("M-03"), graph.findUnreachableSites("DC-01"));

        graph.addEdge("M-02", "M-03", 5.0, 10.0, true);
        assertTrue(graph.isConnected());
        assertTrue(graph.findUnreachableSites("DC-01").isEmpty());
        assertEquals(6, graph.getDirectedEdgeCount());

        // 重复边与非法权值防御
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge("DC-01", "M-01", 2.0, 4.0, true));
        assertThrows(IllegalArgumentException.class,
                () -> graph.addEdge("M-01", "M-03", -1.0, 4.0, true));

        // 删边后重新变为不连通
        assertTrue(graph.removeEdge("M-02", "M-03", true));
        assertFalse(graph.isConnected());
    }

    @Test
    void testOrderPriorityHeapOrderingAndRemoval() {
        OrderPriorityHeap heap = new OrderPriorityHeap(2);
        assertNull(heap.peek());
        assertThrows(NoSuchElementException.class, heap::poll);

        heap.offer(new OrderPriorityHeap.DispatchItem("WB-NORMAL", 1, 300, 5.0, 1000L));
        heap.offer(new OrderPriorityHeap.DispatchItem("WB-VIP-LATE", 3, 240, 2.0, 1001L));
        heap.offer(new OrderPriorityHeap.DispatchItem("WB-VIP-URGENT", 3, 90, 1.5, 1002L));
        heap.offer(new OrderPriorityHeap.DispatchItem("WB-KEY", 2, 120, 4.0, 1003L));

        assertThrows(IllegalArgumentException.class,
                () -> heap.offer(new OrderPriorityHeap.DispatchItem("WB-KEY", 2, 120, 4.0, 1004L)));

        // 自动扩容验证
        assertTrue(heap.capacity() >= 4);
        assertEquals("WB-VIP-URGENT", heap.peek().waybillNo());

        // 快照排序不破坏原堆
        List<String> snapshotOrder = heap.snapshotSorted().stream()
                .map(OrderPriorityHeap.DispatchItem::waybillNo).toList();
        assertEquals(List.of("WB-VIP-URGENT", "WB-VIP-LATE", "WB-KEY", "WB-NORMAL"), snapshotOrder);
        assertEquals(4, heap.size());

        // 按运单号移除中间元素后仍保持堆序
        assertTrue(heap.removeByWaybillNo("WB-VIP-LATE"));
        assertFalse(heap.removeByWaybillNo("WB-NOT-EXIST"));
        assertEquals("WB-VIP-URGENT", heap.poll().waybillNo());
        assertEquals("WB-KEY", heap.poll().waybillNo());
        assertEquals("WB-NORMAL", heap.poll().waybillNo());
        assertTrue(heap.isEmpty());
    }

    @Test
    void testWaybillHashTableRehashAndCrud() {
        WaybillHashTable<String> table = new WaybillHashTable<>(4);
        assertThrows(IllegalArgumentException.class, () -> table.put(" ", "invalid"));

        // 插入 20 条记录触发多次 2 倍扩容
        for (int i = 1; i <= 20; i++) {
            assertNull(table.put("WB2026" + i, "STATUS_" + i));
        }
        assertEquals(20, table.size());
        assertTrue(table.bucketCount() >= 32);
        assertTrue(table.getResizeCount() >= 3);
        assertEquals("STATUS_15", table.get("WB202615"));

        // 更新已有键
        assertEquals("STATUS_15", table.put("WB202615", "DELIVERED"));
        assertEquals("DELIVERED", table.get("WB202615"));
        assertEquals(20, table.size());

        // 删除键
        assertEquals("DELIVERED", table.remove("WB202615"));
        assertNull(table.get("WB202615"));
        assertEquals(19, table.size());
        assertNotNull(table.inspectMetrics().get("loadFactor"));
    }

    @Test
    void testTrackingDoublyLinkedListForwardBackwardAndUndo() {
        TrackingDoublyLinkedList<String> chain = new TrackingDoublyLinkedList<>();
        assertTrue(chain.isEmpty());
        assertThrows(NoSuchElementException.class, chain::removeLast);

        chain.append("商家下单");
        chain.append("调度入堆");
        chain.append("已派单给配送员");
        chain.append("配送完成");

        assertEquals("商家下单", chain.getFirst());
        assertEquals("配送完成", chain.getLast());
        assertEquals(List.of("商家下单", "调度入堆", "已派单给配送员", "配送完成"), chain.toListForward());
        assertEquals(List.of("配送完成", "已派单给配送员", "调度入堆", "商家下单"), chain.toListBackward());

        // 撤销最后一条误操作轨迹
        assertEquals("配送完成", chain.removeLast());
        assertEquals("已派单给配送员", chain.getLast());
        assertEquals(3, chain.size());
    }
}
