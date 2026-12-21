"""
配送路线双向链表模块（datastructure/route_linked_list.py）

独立封装双向链表节点 RouteStopNode 与双向链表 DeliveryRouteLinkedList，
显式维护 head、tail、size 以及 prev / next 指针，用于承载车辆配送停靠链的构建与局部动态调整：
    - insert_head / append           : 头插、尾插（O(1)）
    - insert_after / insert_before   : 指定站点后/前临时插单（定位后 O(1) 改指针）
    - remove_by_site_no              : 按站点撤单/跳过（定位后 O(1) 摘链）
    - move_up / move_down / swap     : 相邻或任意配送停靠点局部重排
    - from_stop_sequence / to_dtos   : 与外部序列 / DTO 双向转换
"""

from dataclasses import dataclass, field
from typing import Dict, List, Optional
from app.schemas import NodeDTO, RouteStopNodeDTO


@dataclass
class RouteStopNode:
    """双向链表停靠节点：保存站点业务属性、前后驱指针及沿链路累加的动态指标。"""

    site_no: str
    site_name: str
    site_type: str = "DELIVERY_POINT"
    weight: float = 0.0
    priority: int = 1
    earliest_minute: int = 0
    latest_minute: int = 1440
    service_min: float = 10.0

    # 动态评估后挂载在节点上的路段与累计指标
    leg_distance: float = 0.0
    leg_time_min: float = 0.0
    cumulative_distance: float = 0.0
    cumulative_load: float = 0.0
    arrival_time_min: float = 0.0
    departure_time_min: float = 0.0
    leg_path: List[str] = field(default_factory=list)

    # 显式前后驱指针
    prev: Optional["RouteStopNode"] = field(default=None, repr=False, compare=False)
    next: Optional["RouteStopNode"] = field(default=None, repr=False, compare=False)

    @classmethod
    def from_node_dto(cls, dto: NodeDTO) -> "RouteStopNode":
        return cls(
            site_no=dto.site_no,
            site_name=dto.site_name,
            site_type=dto.site_type,
            weight=dto.weight,
            priority=dto.priority,
            earliest_minute=dto.earliest_minute,
            latest_minute=dto.latest_minute,
            service_min=dto.service_min,
        )

    def to_dto(self, order_index: int) -> RouteStopNodeDTO:
        return RouteStopNodeDTO(
            order_index=order_index,
            site_no=self.site_no,
            site_name=self.site_name,
            site_type=self.site_type,
            prev_site_no=self.prev.site_no if self.prev is not None else None,
            next_site_no=self.next.site_no if self.next is not None else None,
            weight=round(self.weight, 2),
            priority=self.priority,
            leg_distance=round(self.leg_distance, 3),
            leg_time_min=round(self.leg_time_min, 2),
            cumulative_distance=round(self.cumulative_distance, 3),
            cumulative_load=round(self.cumulative_load, 2),
            arrival_time_min=round(self.arrival_time_min, 2),
            departure_time_min=round(self.departure_time_min, 2),
            leg_path=list(self.leg_path),
        )


class DeliveryRouteLinkedList:
    """
    单车配送停靠序列双向链表。

    结构约定：
        head（出发配送中心）<-> 配送点1 <-> 配送点2 <-> ... <-> tail（返程配送中心）
    所有指针修改方法均严格处理空链表、单节点、头尾节点与非法参数边界。
    """

    def __init__(self, vehicle_id: str = "V1"):
        self.vehicle_id = vehicle_id
        self.head: Optional[RouteStopNode] = None
        self.tail: Optional[RouteStopNode] = None
        self.size: int = 0

    def is_empty(self) -> bool:
        return self.size == 0

    def insert_head(self, node: RouteStopNode) -> RouteStopNode:
        """头插节点：处理空链表与非空链表两种边界，O(1)。"""
        node.prev = None
        node.next = self.head
        if self.head is None:
            # 空链表边界：head 与 tail 同时指向新节点
            self.head = node
            self.tail = node
        else:
            self.head.prev = node
            self.head = node
        self.size += 1
        return node

    def append(self, node: RouteStopNode) -> RouteStopNode:
        """尾插节点：处理空链表与非空链表两种边界，O(1)。"""
        node.next = None
        node.prev = self.tail
        if self.tail is None:
            # 空链表边界：head 与 tail 同时指向新节点
            self.head = node
            self.tail = node
        else:
            self.tail.next = node
            self.tail = node
        self.size += 1
        return node

    def find_delivery_node(self, site_no: str) -> Optional[RouteStopNode]:
        """查找中间配送停靠节点（跳过首尾配送中心锚点），避免误定位到起终点中心。"""
        cur = self.head
        while cur is not None:
            is_anchor = cur is self.head or cur is self.tail
            if not is_anchor and cur.site_no == site_no:
                return cur
            cur = cur.next
        return None

    def find_first(self, site_no: str) -> Optional[RouteStopNode]:
        """从 head 向后查找首个匹配站点编号的节点（包含出发中心 head）。"""
        cur = self.head
        while cur is not None:
            if cur.site_no == site_no:
                return cur
            cur = cur.next
        return None

    def contains_delivery_site(self, site_no: str) -> bool:
        return self.find_delivery_node(site_no) is not None

    def insert_after(self, anchor_site_no: str, new_node: RouteStopNode) -> RouteStopNode:
        """
        临时插单：将 new_node 插入到 anchor_site_no 之后。
        边界检查：
            1. 禁止插入到返程中心 tail 之后（破坏闭环）；若传入 anchor 为出发中心 head，则合法插在首位配送点位置；
            2. 若新节点已在配送链中，拒绝重复插单；
            3. 正确维护 anchor.next / new_node.prev / new_node.next / old_next.prev 四条指针。
        """
        if self.contains_delivery_site(new_node.site_no):
            raise ValueError(f"站点 {new_node.site_no} 已在车辆 {self.vehicle_id} 的配送链中，无需重复插单")

        anchor = self.find_delivery_node(anchor_site_no)
        if anchor is None and self.head is not None and self.head.site_no == anchor_site_no:
            anchor = self.head
        if anchor is None:
            raise ValueError(f"未找到参考停靠点: {anchor_site_no}")
        if anchor is self.tail and self.size >= 2 and self.head is not self.tail:
            raise ValueError("不能在返程配送中心之后插入停靠点")

        old_next = anchor.next
        new_node.prev = anchor
        new_node.next = old_next
        anchor.next = new_node
        if old_next is not None:
            old_next.prev = new_node
        else:
            # 链表原本只有单节点时更新 tail
            self.tail = new_node
        self.size += 1
        return new_node

    def insert_before(self, anchor_site_no: str, new_node: RouteStopNode) -> RouteStopNode:
        """
        临时插单：将 new_node 插入到 anchor_site_no 之前。
        边界检查：不允许插入到出发配送中心 head 之前；支持在返程中心 tail 之前追加到末尾配送点。
        """
        if self.contains_delivery_site(new_node.site_no):
            raise ValueError(f"站点 {new_node.site_no} 已在车辆 {self.vehicle_id} 的配送链中，无需重复插单")

        anchor = self.find_delivery_node(anchor_site_no)
        if anchor is None and self.tail is not None and self.tail.site_no == anchor_site_no:
            anchor = self.tail
        if anchor is None:
            raise ValueError(f"未找到参考停靠点: {anchor_site_no}")
        if anchor is self.head:
            raise ValueError("不能在出发配送中心之前插入停靠点")

        old_prev = anchor.prev
        new_node.next = anchor
        new_node.prev = old_prev
        anchor.prev = new_node
        if old_prev is not None:
            old_prev.next = new_node
        else:
            self.head = new_node
        self.size += 1
        return new_node

    def remove_by_site_no(self, site_no: str) -> RouteStopNode:
        """
        撤单/跳过：按站点编号从链表中摘除配送节点（保护首尾配送中心不被误删）。
        指针调整：将 target.prev 与 target.next 直接相连，并清空被删节点指针防悬垂引用。
        """
        if self.size == 0:
            raise ValueError("配送链为空，无法撤单")
        target = self.find_delivery_node(site_no)
        if target is None:
            raise ValueError(f"未找到可移除的配送停靠点: {site_no}")
        return self._unlink(target)

    def _unlink(self, target: RouteStopNode) -> RouteStopNode:
        prev_node = target.prev
        next_node = target.next

        if prev_node is not None:
            prev_node.next = next_node
        else:
            self.head = next_node

        if next_node is not None:
            next_node.prev = prev_node
        else:
            self.tail = prev_node

        target.prev = None
        target.next = None
        self.size -= 1
        return target

    def move_up(self, site_no: str) -> bool:
        """将指定配送节点与前一个配送节点互换位置（上移一位），不会越过出发中心 head。"""
        target = self.find_delivery_node(site_no)
        if target is None:
            raise ValueError(f"未找到配送停靠点: {site_no}")
        prev_node = target.prev
        if prev_node is None or prev_node is self.head:
            return False
        self._swap_adjacent(prev_node, target)
        return True

    def move_down(self, site_no: str) -> bool:
        """将指定配送节点与后一个配送节点互换位置（下移一位），不会越过返程中心 tail。"""
        target = self.find_delivery_node(site_no)
        if target is None:
            raise ValueError(f"未找到配送停靠点: {site_no}")
        next_node = target.next
        if next_node is None or next_node is self.tail:
            return False
        self._swap_adjacent(target, next_node)
        return True

    def swap_sites(self, site_a: str, site_b: str) -> bool:
        """局部重排：直接通过指针重连互换两个配送停靠节点（处理相邻与非相邻两种情况）。"""
        if site_a == site_b:
            return False
        node_a = self.find_delivery_node(site_a)
        node_b = self.find_delivery_node(site_b)
        if node_a is None or node_b is None:
            raise ValueError(f"待互换的配送停靠点不存在: {site_a}, {site_b}")

        if node_a.next is node_b:
            self._swap_adjacent(node_a, node_b)
            return True
        if node_b.next is node_a:
            self._swap_adjacent(node_b, node_a)
            return True

        # 非相邻节点互换：同时重连前后四个相邻邻居的指针
        a_prev, a_next = node_a.prev, node_a.next
        b_prev, b_next = node_b.prev, node_b.next

        if a_prev is not None:
            a_prev.next = node_b
        else:
            self.head = node_b
        if a_next is not None:
            a_next.prev = node_b
        else:
            self.tail = node_b

        if b_prev is not None:
            b_prev.next = node_a
        else:
            self.head = node_a
        if b_next is not None:
            b_next.prev = node_a
        else:
            self.tail = node_a

        node_a.prev, node_a.next = b_prev, b_next
        node_b.prev, node_b.next = a_prev, a_next
        return True

    def _swap_adjacent(self, first: RouteStopNode, second: RouteStopNode) -> None:
        """O(1) 互换相邻节点 first <-> second，维护外侧前驱与后继指针。"""
        before = first.prev
        after = second.next

        if before is not None:
            before.next = second
        else:
            self.head = second

        if after is not None:
            after.prev = first
        else:
            self.tail = first

        second.prev = before
        second.next = first
        first.prev = second
        first.next = after

    def to_stop_sequence(self) -> List[str]:
        """正向遍历链表，导出站点编号列表。"""
        seq: List[str] = []
        cur = self.head
        while cur is not None:
            seq.append(cur.site_no)
            cur = cur.next
        return seq

    def to_node_dtos(self) -> List[RouteStopNodeDTO]:
        """正向遍历链表，导出供 REST API / 前端展示的节点 DTO 列表。"""
        dtos: List[RouteStopNodeDTO] = []
        cur = self.head
        idx = 0
        while cur is not None:
            dtos.append(cur.to_dto(order_index=idx))
            cur = cur.next
            idx += 1
        return dtos

    def iter_nodes(self) -> List[RouteStopNode]:
        items: List[RouteStopNode] = []
        cur = self.head
        while cur is not None:
            items.append(cur)
            cur = cur.next
        return items

    @classmethod
    def from_stop_sequence(
        cls,
        vehicle_id: str,
        stop_sequence: List[str],
        nodes_map: Dict[str, NodeDTO],
    ) -> "DeliveryRouteLinkedList":
        """从站点序列与站点元信息构建双向链表实例。"""
        linked_list = cls(vehicle_id=vehicle_id)
        for site_no in stop_sequence:
            dto = nodes_map.get(site_no)
            if dto is not None:
                linked_list.append(RouteStopNode.from_node_dto(dto))
            else:
                linked_list.append(RouteStopNode(site_no=site_no, site_name=site_no))
        return linked_list
