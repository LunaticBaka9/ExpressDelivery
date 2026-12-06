package com.lunaticbaka.backend.graph;

import com.lunaticbaka.backend.model.ShortestPathResult;
import com.lunaticbaka.backend.model.SiteNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 纯双向无向图邻接矩阵与通车状态测试
 */
class UndirectedRoadGraphTest {

    private List<SiteNode> sampleNodes() {
        return List.of(
                new SiteNode("A01", "中心仓库", "CENTER"),
                new SiteNode("B01", "北区站", "DELIVERY_POINT"),
                new SiteNode("C01", "南区站", "DELIVERY_POINT"),
                new SiteNode("D01", "东城站", "DELIVERY_POINT")
        );
    }

    @Test
    void testSymmetricMatrixAndMultiHopPath() {
        UndirectedRoadGraph graph = new UndirectedRoadGraph();
        // 稀疏无向图：A01 不直连 D01，必须经过 C01 或 B01
        List<UndirectedRoadGraph.UndirectedEdgeSpec> edges = List.of(
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "B01", 4.0, 8.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "C01", 3.0, 6.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("B01", "D01", 5.0, 10.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("C01", "D01", 4.0, 8.0, 1, 1.0)
        );
        graph.buildFrom(sampleNodes(), edges);

        assertTrue(graph.isSymmetric());
        assertTrue(graph.isConnectedBfs());
        assertTrue(graph.isConnectedDfs());
        assertEquals(4, graph.getOpenEdgeCount());

        ShortestPathResult fwd = graph.shortestPath("A01", "D01");
        ShortestPathResult rev = graph.shortestPath("D01", "A01");
        assertTrue(fwd.isReachable());
        assertTrue(rev.isReachable());
        assertEquals(List.of("A01", "C01", "D01"), fwd.getSiteNos());
        assertEquals(List.of("D01", "C01", "A01"), rev.getSiteNos());
        assertEquals(7.0, fwd.getTotalDistance(), 1e-6);
        assertEquals(fwd.getTotalDistance(), rev.getTotalDistance(), 1e-6);
    }

    @Test
    void testClosedRoadDetourAndUnreachable() {
        UndirectedRoadGraph graph = new UndirectedRoadGraph();
        // 封掉 C01 <-> D01 (status = 0)，应绕行 A01 -> B01 -> D01
        List<UndirectedRoadGraph.UndirectedEdgeSpec> detourEdges = List.of(
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "B01", 4.0, 8.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "C01", 3.0, 6.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("B01", "D01", 5.0, 10.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("C01", "D01", 4.0, 8.0, 0, 1.0)
        );
        graph.buildFrom(sampleNodes(), detourEdges);
        assertEquals(3, graph.getOpenEdgeCount());
        assertEquals(1, graph.getClosedEdgeCount());
        assertTrue(graph.isConnectedBfs());

        ShortestPathResult detour = graph.shortestPath("A01", "D01");
        assertTrue(detour.isReachable());
        assertEquals(List.of("A01", "B01", "D01"), detour.getSiteNos());
        assertEquals(9.0, detour.getTotalDistance(), 1e-6);

        // 再封掉 B01 <-> D01，D01 变为不可达
        List<UndirectedRoadGraph.UndirectedEdgeSpec> blockedEdges = List.of(
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "B01", 4.0, 8.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("A01", "C01", 3.0, 6.0, 1, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("B01", "D01", 5.0, 10.0, 0, 1.0),
                new UndirectedRoadGraph.UndirectedEdgeSpec("C01", "D01", 4.0, 8.0, 0, 1.0)
        );
        graph.buildFrom(sampleNodes(), blockedEdges);
        assertFalse(graph.isConnectedBfs());
        assertFalse(graph.isConnectedDfs());
        assertFalse(graph.shortestPath("A01", "D01").isReachable());
    }
}
