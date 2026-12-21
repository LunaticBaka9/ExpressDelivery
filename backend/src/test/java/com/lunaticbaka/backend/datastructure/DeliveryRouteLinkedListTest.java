package com.lunaticbaka.backend.datastructure;

import com.lunaticbaka.backend.dto.plan.RouteStopNodeDto;
import com.lunaticbaka.backend.graph.UndirectedRoadGraph;
import com.lunaticbaka.backend.model.SiteNode;
import com.lunaticbaka.backend.service.RouteChainService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 双向链表（DeliveryRouteLinkedList）指针操作、边界条件、DTO 转换与无向图联动单元测试
 */
class DeliveryRouteLinkedListTest {

    @Test
    void testEmptySingleNodeHeadTailInsertAndBoundaryChecks() {
        DeliveryRouteLinkedList list = new DeliveryRouteLinkedList("V1");
        assertTrue(list.isEmpty());
        assertNull(list.getHead());
        assertNull(list.getTail());
        assertThrows(IllegalStateException.class, () -> list.removeBySiteNo("B01"));

        // 空链表头插 -> 单节点 head == tail
        list.insertHead(new RouteStopNode("A01", "中心仓", "CENTER"));
        assertEquals(1, list.size());
        assertSame(list.getHead(), list.getTail());
        assertNull(list.getHead().getPrev());
        assertNull(list.getTail().getNext());
        // 单节点出发中心前禁止插单
        assertThrows(IllegalArgumentException.class,
                () -> list.insertBefore("A01", new RouteStopNode("D01", "东城站", "DELIVERY_POINT")));

        // 尾插构建闭环：A01 -> B01 -> C01 -> A01
        list.append(new RouteStopNode("B01", "北区站", "DELIVERY_POINT"));
        list.append(new RouteStopNode("C01", "南区站", "DELIVERY_POINT"));
        list.append(new RouteStopNode("A01", "中心仓", "CENTER"));
        assertEquals(List.of("A01", "B01", "C01", "A01"), list.toSiteNoList());
        assertEquals(List.of("A01", "C01", "B01", "A01"), list.toSiteNoListBackward());

        // 保护首尾中心锚点：不能移除中心，但允许在返程中心前追加停靠点
        assertThrows(IllegalArgumentException.class, () -> list.removeBySiteNo("A01"));
        list.insertBefore("A01", new RouteStopNode("D01", "东城站", "DELIVERY_POINT"));
        assertEquals(List.of("A01", "B01", "C01", "D01", "A01"), list.toSiteNoList());
    }

    @Test
    void testInsertAfterBeforeRemoveMoveSwapAndDtoRoundTrip() {
        DeliveryRouteLinkedList list = DeliveryRouteLinkedList.fromSiteNoList(
                "V1", List.of("A01", "B01", "C01", "A01"));

        // 指定站点后临时插单
        list.insertAfter("B01", new RouteStopNode("D01", "东城站", "DELIVERY_POINT"));
        assertEquals(List.of("A01", "B01", "D01", "C01", "A01"), list.toSiteNoList());
        assertEquals(List.of("A01", "C01", "D01", "B01", "A01"), list.toSiteNoListBackward());

        // 重复插单拦截
        assertThrows(IllegalArgumentException.class,
                () -> list.insertAfter("C01", new RouteStopNode("D01", "重复东城站", "DELIVERY_POINT")));

        // 指定站点前插单
        list.insertBefore("B01", new RouteStopNode("E01", "西城站", "DELIVERY_POINT"));
        assertEquals(List.of("A01", "E01", "B01", "D01", "C01", "A01"), list.toSiteNoList());

        // 相邻上移与下移（含首尾边界）
        assertFalse(list.moveUp("E01"));
        assertTrue(list.moveDown("E01"));
        assertEquals(List.of("A01", "B01", "E01", "D01", "C01", "A01"), list.toSiteNoList());

        // 非相邻节点直接指针互换
        assertTrue(list.swap("B01", "C01"));
        assertEquals(List.of("A01", "C01", "E01", "D01", "B01", "A01"), list.toSiteNoList());
        assertEquals(List.of("A01", "B01", "D01", "E01", "C01", "A01"), list.toSiteNoListBackward());

        // 局部重定位与撤单
        list.relocateAfter("D01", "A01");
        assertEquals(List.of("A01", "D01", "C01", "E01", "B01", "A01"), list.toSiteNoList());
        RouteStopNode removed = list.removeBySiteNo("E01");
        assertNull(removed.getPrev());
        assertNull(removed.getNext());
        assertEquals(List.of("A01", "D01", "C01", "B01", "A01"), list.toSiteNoList());

        // DTO 双向转换与 prev/next 引用一致性
        List<RouteStopNodeDto> dtos = list.toDtoList();
        assertEquals(5, dtos.size());
        assertNull(dtos.get(0).getPrevSiteNo());
        assertEquals("D01", dtos.get(0).getNextSiteNo());
        assertEquals("A01", dtos.get(1).getPrevSiteNo());
        assertEquals("C01", dtos.get(1).getNextSiteNo());
        assertNull(dtos.get(4).getNextSiteNo());

        DeliveryRouteLinkedList restored = DeliveryRouteLinkedList.fromDtoList("V1", dtos);
        assertEquals(list.toSiteNoList(), restored.toSiteNoList());
        assertEquals(list.toSiteNoListBackward(), restored.toSiteNoListBackward());
    }

    @Test
    void testLinkedListRecalculationWithUndirectedRoadGraph() {
        UndirectedRoadGraph graph = new UndirectedRoadGraph();
        graph.buildFrom(
                List.of(
                        new SiteNode("A01", "中心仓", "CENTER"),
                        new SiteNode("B01", "北区站", "DELIVERY_POINT"),
                        new SiteNode("C01", "南区站", "DELIVERY_POINT"),
                        new SiteNode("D01", "东城站", "DELIVERY_POINT")
                ),
                List.of(
                        new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "B01", 4.0, 8.0, 1, 1.0),
                        new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "C01", 3.0, 6.0, 1, 1.0),
                        new UndirectedRoadGraph.UndirectedEdgeSpec("B01", "D01", 5.0, 10.0, 1, 1.0),
                        new UndirectedRoadGraph.UndirectedEdgeSpec("C01", "D01", 4.0, 8.0, 1, 1.0)
                )
        );

        DeliveryRouteLinkedList list = new DeliveryRouteLinkedList("V1");
        list.append(new RouteStopNode("A01", "中心仓", "CENTER"));
        RouteStopNode b = new RouteStopNode("B01", "北区站", "DELIVERY_POINT");
        b.setWeight(20.0);
        list.append(b);
        RouteStopNode d = new RouteStopNode("D01", "东城站", "DELIVERY_POINT");
        d.setWeight(15.0);
        list.append(d);
        list.append(new RouteStopNode("A01", "中心仓", "CENTER"));

        RouteChainService chainService = new RouteChainService();
        chainService.recalculateMetricsOnGraph(list, graph);

        // A01 -> B01 (4km) -> D01 (5km) -> A01 (经 C01 中转 4+3=7km)，总里程 16km，总载重 35kg
        assertEquals(16.0, list.getTail().getCumulativeDistance(), 1e-6);
        assertEquals(35.0, list.getTail().getCumulativeLoad(), 1e-6);
        assertEquals(List.of("D01", "C01", "A01"), list.getTail().getLegPath());
    }
}
