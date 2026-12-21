package com.lunaticbaka.backend.datastructure;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * 【数据结构：双向链表（Doubly Linked List）——带头尾哨兵节点】
 *
 * <p>自定义核心数据结构（四）：带头尾哨兵节点的双向链表（TrackingDoublyLinkedList）
 *
 * <p>设计理由与业务对应：
 * 每票运单的物流流转轨迹（下单 -> 审核入队 -> AI规划派单 -> 揽收 -> 配送中 -> 签收/异常）
 * 需要按时间顺序高效追加（O(1)），同时需要支持前端正序/倒序时间线展示，
 * 以及管理员误操作时的最近一条轨迹回退撤销（removeLast，O(1)）。
 * 使用带 head/tail 哨兵节点的双向链表可以消除空链表插入删除的分支特判，代码简洁且健壮。
 */
public class TrackingDoublyLinkedList<T> {

    /** 【数据结构：双向链表节点】包含前驱指针 prev 与后继指针 next，支持 O(1) 双向移动与尾删 */
    private static class Node<T> {
        T data;
        Node<T> prev;
        Node<T> next;

        Node(T data) {
            this.data = data;
        }
    }

    private final Node<T> headSentinel;
    private final Node<T> tailSentinel;
    private int size;

    public TrackingDoublyLinkedList() {
        this.headSentinel = new Node<>(null);
        this.tailSentinel = new Node<>(null);
        this.headSentinel.next = this.tailSentinel;
        this.tailSentinel.prev = this.headSentinel;
        this.size = 0;
    }

    /**
     * JSON 数组恢复入口：逐节点重建 prev/next，不序列化或反序列化指针字段。
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public TrackingDoublyLinkedList(List<T> data) {
        this();
        if (data != null) {
            for (T item : data) {
                append(item);
            }
        }
    }

    /**
     * 在链表尾部追加轨迹节点，时间复杂度 O(1)
     */
    public void append(T data) {
        if (data == null) {
            throw new IllegalArgumentException("轨迹节点数据不能为空");
        }
        Node<T> newNode = new Node<>(data);
        Node<T> last = tailSentinel.prev;
        last.next = newNode;
        newNode.prev = last;
        newNode.next = tailSentinel;
        tailSentinel.prev = newNode;
        size++;
    }

    /**
     * 获取首节点（最早轨迹），时间复杂度 O(1)
     */
    public T getFirst() {
        if (size == 0) {
            return null;
        }
        return headSentinel.next.data;
    }

    /**
     * 获取尾节点（最新状态轨迹），时间复杂度 O(1)
     */
    public T getLast() {
        if (size == 0) {
            return null;
        }
        return tailSentinel.prev.data;
    }

    /**
     * 撤销/移除最后一个轨迹节点，时间复杂度 O(1)
     */
    public T removeLast() {
        if (size == 0) {
            throw new NoSuchElementException("物流轨迹链为空，无法撤销");
        }
        Node<T> last = tailSentinel.prev;
        Node<T> beforeLast = last.prev;
        beforeLast.next = tailSentinel;
        tailSentinel.prev = beforeLast;
        last.prev = null;
        last.next = null;
        size--;
        return last.data;
    }

    /**
     * 正向遍历（按时间先后顺序），时间复杂度 O(n)
     */
    @JsonValue
    public List<T> toListForward() {
        List<T> result = new ArrayList<>(size);
        Node<T> cur = headSentinel.next;
        while (cur != tailSentinel) {
            result.add(cur.data);
            cur = cur.next;
        }
        return result;
    }

    /**
     * 逆向遍历（最新动态置顶展示），时间复杂度 O(n)
     */
    public List<T> toListBackward() {
        List<T> result = new ArrayList<>(size);
        Node<T> cur = tailSentinel.prev;
        while (cur != headSentinel) {
            result.add(cur.data);
            cur = cur.prev;
        }
        return result;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        headSentinel.next = tailSentinel;
        tailSentinel.prev = headSentinel;
        size = 0;
    }
}
