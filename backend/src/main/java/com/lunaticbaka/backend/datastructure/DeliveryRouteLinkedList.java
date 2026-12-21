package com.lunaticbaka.backend.datastructure;

import com.lunaticbaka.backend.dto.plan.RouteStopNodeDto;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 配送停靠序列双向链表（DeliveryRouteLinkedList）
 *
 * <p>核心结构设计：
 * 显式维护 {@code head}（出发配送中心）、{@code tail}（返程配送中心）、{@code size} 以及每个节点的
 * {@code prev}/{@code next} 指针，承担单车配送停靠序列的构建、临时插单、撤单摘除与局部顺序重排。
 *
 * <p>相比普通数组在中间位置插删需要 O(N) 整体搬移元素，双向链表在定位节点后仅需调整常数条前驱/后继指针（O(1)），
 * 且可直接通过 {@code prev}/{@code next} 访问受影响的相邻路段。
 */
public class DeliveryRouteLinkedList {

    private final String vehicleId;
    private RouteStopNode head;
    private RouteStopNode tail;
    private int size;

    public DeliveryRouteLinkedList(String vehicleId) {
        this.vehicleId = (vehicleId == null || vehicleId.isBlank()) ? "V1" : vehicleId.trim();
        this.head = null;
        this.tail = null;
        this.size = 0;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public RouteStopNode getHead() {
        return head;
    }

    public RouteStopNode getTail() {
        return tail;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * 头插节点（O(1)）：
     * - 空链表边界：head 与 tail 同时指向新节点；
     * - 非空链表边界：原 head.prev 指向新节点，newNode.next 指向原 head，更新 head。
     */
    public RouteStopNode insertHead(RouteStopNode node) {
        requireNonNullNode(node);
        node.prev = null;
        node.next = head;
        if (head == null) {
            head = node;
            tail = node;
        } else {
            head.prev = node;
            head = node;
        }
        size++;
        return node;
    }

    /**
     * 尾插节点（O(1)）：
     * - 空链表边界：head 与 tail 同时指向新节点；
     * - 非空链表边界：原 tail.next 指向新节点，newNode.prev 指向原 tail，更新 tail。
     */
    public RouteStopNode append(RouteStopNode node) {
        requireNonNullNode(node);
        node.next = null;
        node.prev = tail;
        if (tail == null) {
            head = node;
            tail = node;
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
        return node;
    }

    /**
     * 查找中间配送停靠节点（跳过首尾配送中心锚点），避免误定位起终点。
     */
    public RouteStopNode findDeliveryNode(String siteNo) {
        if (siteNo == null || siteNo.isBlank()) {
            return null;
        }
        RouteStopNode cur = head;
        while (cur != null) {
            boolean isCenterAnchor = (cur == head) || (cur == tail);
            if (!isCenterAnchor && Objects.equals(cur.getSiteNo(), siteNo)) {
                return cur;
            }
            cur = cur.next;
        }
        return null;
    }

    /**
     * 查找首个匹配站点编号的节点（含首尾锚点）。
     */
    public RouteStopNode findFirst(String siteNo) {
        if (siteNo == null || siteNo.isBlank()) {
            return null;
        }
        RouteStopNode cur = head;
        while (cur != null) {
            if (Objects.equals(cur.getSiteNo(), siteNo)) {
                return cur;
            }
            cur = cur.next;
        }
        return null;
    }

    public boolean containsDeliverySite(String siteNo) {
        return findDeliveryNode(siteNo) != null;
    }

    /**
     * 临时插单：将 newNode 插入到 anchorSiteNo 之后。
     *
     * <p>边界与指针调整：
     * 1. 若新节点已在中间配送链中，拒绝重复插入；
     * 2. 允许锚点为出发中心 head（插为第一个配送点），禁止锚点为返程中心 tail（避免破坏闭环）；
     * 3. 调整 4 条指针：newNode.prev = anchor，newNode.next = oldNext，anchor.next = newNode，
     *    若 oldNext != null 则 oldNext.prev = newNode，否则更新 tail = newNode。
     */
    public RouteStopNode insertAfter(String anchorSiteNo, RouteStopNode newNode) {
        requireNonNullNode(newNode);
        if (containsDeliverySite(newNode.getSiteNo())) {
            throw new IllegalArgumentException("站点 " + newNode.getSiteNo() + " 已存在于车辆 " + vehicleId + " 路线中");
        }
        RouteStopNode anchor = findDeliveryNode(anchorSiteNo);
        if (anchor == null && head != null && Objects.equals(head.getSiteNo(), anchorSiteNo)) {
            anchor = head;
        }
        if (anchor == null) {
            throw new IllegalArgumentException("未找到参考停靠点: " + anchorSiteNo);
        }
        if (anchor == tail && size >= 2 && head != tail) {
            throw new IllegalArgumentException("不允许在返程配送中心之后插入停靠点");
        }

        RouteStopNode oldNext = anchor.next;
        newNode.prev = anchor;
        newNode.next = oldNext;
        anchor.next = newNode;
        if (oldNext != null) {
            oldNext.prev = newNode;
        } else {
            // 单节点链表尾插边界：同步更新 tail
            tail = newNode;
        }
        size++;
        return newNode;
    }

    /**
     * 临时插单：将 newNode 插入到 anchorSiteNo 之前。
     *
     * <p>边界与指针调整：
     * 1. 允许锚点为返程中心 tail（插为最后一个配送点），禁止在出发中心 head 之前插入；
     * 2. 调整 4 条指针并处理 oldPrev == null 时的 head 更新边界。
     */
    public RouteStopNode insertBefore(String anchorSiteNo, RouteStopNode newNode) {
        requireNonNullNode(newNode);
        if (containsDeliverySite(newNode.getSiteNo())) {
            throw new IllegalArgumentException("站点 " + newNode.getSiteNo() + " 已存在于车辆 " + vehicleId + " 路线中");
        }
        RouteStopNode anchor = findDeliveryNode(anchorSiteNo);
        if (anchor == null && tail != null && Objects.equals(tail.getSiteNo(), anchorSiteNo)) {
            anchor = tail;
        }
        if (anchor == null) {
            throw new IllegalArgumentException("未找到参考停靠点: " + anchorSiteNo);
        }
        if (anchor == head) {
            throw new IllegalArgumentException("不允许在出发配送中心之前插入停靠点");
        }

        RouteStopNode oldPrev = anchor.prev;
        newNode.next = anchor;
        newNode.prev = oldPrev;
        anchor.prev = newNode;
        if (oldPrev != null) {
            oldPrev.next = newNode;
        } else {
            head = newNode;
        }
        size++;
        return newNode;
    }

    /**
     * 撤单/跳过：按站点编号摘除中间配送停靠节点（保护首尾配送中心锚点）。
     */
    public RouteStopNode removeBySiteNo(String siteNo) {
        if (isEmpty()) {
            throw new IllegalStateException("配送链为空，无法移除节点");
        }
        RouteStopNode target = findDeliveryNode(siteNo);
        if (target == null) {
            throw new IllegalArgumentException("未找到可移除的配送停靠点: " + siteNo);
        }
        return unlink(target);
    }

    /**
     * 通用摘链方法（O(1)）：正确处理单节点、头节点、尾节点及中间节点 4 种指针边界，
     * 并清空被摘除节点的 prev / next 指针以防止内存泄漏和悬垂引用。
     */
    private RouteStopNode unlink(RouteStopNode target) {
        RouteStopNode prevNode = target.prev;
        RouteStopNode nextNode = target.next;

        if (prevNode != null) {
            prevNode.next = nextNode;
        } else {
            head = nextNode;
        }

        if (nextNode != null) {
            nextNode.prev = prevNode;
        } else {
            tail = prevNode;
        }

        target.prev = null;
        target.next = null;
        size--;
        return target;
    }

    /**
     * 局部上移一位（与前驱配送点互换），边界：不会越过出发中心 head。
     */
    public boolean moveUp(String siteNo) {
        RouteStopNode target = findDeliveryNode(siteNo);
        if (target == null) {
            throw new IllegalArgumentException("未找到配送停靠点: " + siteNo);
        }
        RouteStopNode prevNode = target.prev;
        if (prevNode == null || prevNode == head) {
            return false;
        }
        swapAdjacent(prevNode, target);
        return true;
    }

    /**
     * 局部下移一位（与后继配送点互换），边界：不会越过返程中心 tail。
     */
    public boolean moveDown(String siteNo) {
        RouteStopNode target = findDeliveryNode(siteNo);
        if (target == null) {
            throw new IllegalArgumentException("未找到配送停靠点: " + siteNo);
        }
        RouteStopNode nextNode = target.next;
        if (nextNode == null || nextNode == tail) {
            return false;
        }
        swapAdjacent(target, nextNode);
        return true;
    }

    /**
     * 局部重排：通过直接修改指针互换两个配送停靠节点（兼容相邻与非相邻两种拓扑）。
     */
    public boolean swap(String siteA, String siteB) {
        if (Objects.equals(siteA, siteB)) {
            return false;
        }
        RouteStopNode nodeA = findDeliveryNode(siteA);
        RouteStopNode nodeB = findDeliveryNode(siteB);
        if (nodeA == null || nodeB == null) {
            throw new IllegalArgumentException("待互换的配送停靠点不存在: " + siteA + ", " + siteB);
        }

        if (nodeA.next == nodeB) {
            swapAdjacent(nodeA, nodeB);
            return true;
        }
        if (nodeB.next == nodeA) {
            swapAdjacent(nodeB, nodeA);
            return true;
        }

        // 非相邻节点互换：先缓存 4 条外侧指针再对称重连
        RouteStopNode aPrev = nodeA.prev;
        RouteStopNode aNext = nodeA.next;
        RouteStopNode bPrev = nodeB.prev;
        RouteStopNode bNext = nodeB.next;

        if (aPrev != null) aPrev.next = nodeB; else head = nodeB;
        if (aNext != null) aNext.prev = nodeB; else tail = nodeB;

        if (bPrev != null) bPrev.next = nodeA; else head = nodeA;
        if (bNext != null) bNext.prev = nodeA; else tail = nodeA;

        nodeA.prev = bPrev;
        nodeA.next = bNext;
        nodeB.prev = aPrev;
        nodeB.next = aNext;
        return true;
    }

    /**
     * 局部重定位：将配送节点从当前位置 O(1) 摘除并重新插入到指定锚点之后。
     */
    public void relocateAfter(String siteNo, String anchorSiteNo) {
        if (Objects.equals(siteNo, anchorSiteNo)) {
            return;
        }
        RouteStopNode target = removeBySiteNo(siteNo);
        try {
            insertAfter(anchorSiteNo, target);
        } catch (RuntimeException ex) {
            // 若目标锚点非法，抛出明确异常前不做静默吞没
            throw ex;
        }
    }

    /**
     * O(1) 互换相邻节点 first <-> second，精确维护外侧 before / after 指针。
     */
    private void swapAdjacent(RouteStopNode first, RouteStopNode second) {
        RouteStopNode before = first.prev;
        RouteStopNode after = second.next;

        if (before != null) {
            before.next = second;
        } else {
            head = second;
        }

        if (after != null) {
            after.prev = first;
        } else {
            tail = first;
        }

        second.prev = before;
        second.next = first;
        first.prev = second;
        first.next = after;
    }

    /** 正向遍历导出站点编号序列 */
    public List<String> toSiteNoList() {
        List<String> list = new ArrayList<>(size);
        RouteStopNode cur = head;
        while (cur != null) {
            list.add(cur.getSiteNo());
            cur = cur.next;
        }
        return list;
    }

    /** 反向遍历导出站点编号序列（用于校验 prev 链完整性） */
    public List<String> toSiteNoListBackward() {
        List<String> list = new ArrayList<>(size);
        RouteStopNode cur = tail;
        while (cur != null) {
            list.add(cur.getSiteNo());
            cur = cur.prev;
        }
        return list;
    }

    /** 正向遍历导出序列化 DTO 列表 */
    public List<RouteStopNodeDto> toDtoList() {
        List<RouteStopNodeDto> result = new ArrayList<>(size);
        RouteStopNode cur = head;
        int idx = 0;
        while (cur != null) {
            result.add(cur.toDto(idx++));
            cur = cur.next;
        }
        return result;
    }

    /** 从 DTO 列表还原为双向链表 */
    public static DeliveryRouteLinkedList fromDtoList(String vehicleId, List<RouteStopNodeDto> dtos) {
        DeliveryRouteLinkedList list = new DeliveryRouteLinkedList(vehicleId);
        if (dtos != null) {
            for (RouteStopNodeDto dto : dtos) {
                list.append(RouteStopNode.fromDto(dto));
            }
        }
        return list;
    }

    /** 从站点编号列表构建基础双向链表 */
    public static DeliveryRouteLinkedList fromSiteNoList(String vehicleId, List<String> siteNos) {
        DeliveryRouteLinkedList list = new DeliveryRouteLinkedList(vehicleId);
        if (siteNos != null) {
            for (int i = 0; i < siteNos.size(); i++) {
                String no = siteNos.get(i);
                String type = (i == 0 || i == siteNos.size() - 1) ? "CENTER" : "DELIVERY_POINT";
                list.append(new RouteStopNode(no, no, type));
            }
        }
        return list;
    }

    private static void requireNonNullNode(RouteStopNode node) {
        if (node == null) {
            throw new IllegalArgumentException("停靠节点不能为空");
        }
        if (node.prev != null || node.next != null) {
            throw new IllegalArgumentException("待插入节点已挂接在其他链表中，请先摘链或新建节点");
        }
    }
}
