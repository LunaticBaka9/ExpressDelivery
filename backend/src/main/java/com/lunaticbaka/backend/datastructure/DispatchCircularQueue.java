package com.lunaticbaka.backend.datastructure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * 【数据结构：队列（Queue）+ 循环数组（Circular Array）——基于循环数组实现的泛型 FIFO 队列】
 *
 * <p>设计理由与业务对应：
 * 1) 在快递分拨中心“运单入站缓冲/待审核分拣”场景中，普通新运单按到达先后顺序（FIFO，First-In-First-Out）排队进入分拣线；
 * 2) 在路网图的广度优先搜索（BFS）连通性检测中，需要标准先进先出队列按层扩展邻接站点。
 * 相比普通数组出队时需 O(n) 整体搬移元素，循环数组通过 {@code head}（队头）和 {@code tail}（队尾）指针取模回绕，
 * 实现均摊 O(1) 入队（enqueue）与 O(1) 出队（dequeue），并支持容量满时自动 2 倍扩容。
 *
 * <p>时间与空间复杂度：
 * - enqueue(入队)：均摊 O(1)（触发扩容时 O(n)）
 * - dequeue(出队) / peek(查看队头)：O(1)
 * - 空间复杂度：O(n)
 */
public class DispatchCircularQueue<T> {

    private static final int DEFAULT_CAPACITY = 16;

    /** 【数据结构：循环数组】底层定长数组，配合 head/tail 取模构成环形缓冲区 */
    private Object[] elements;
    private int head;
    private int tail;
    private int size;

    public DispatchCircularQueue() {
        this(DEFAULT_CAPACITY);
    }

    public DispatchCircularQueue(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("循环队列初始容量必须大于 0");
        }
        this.elements = new Object[initialCapacity];
        this.head = 0;
        this.tail = 0;
        this.size = 0;
    }

    /**
     * 入队（FIFO）：将元素写入队尾，空间满时触发 2 倍扩容并展开环形数据，均摊时间复杂度 O(1)。
     */
    public void enqueue(T item) {
        if (item == null) {
            throw new IllegalArgumentException("入队元素不能为空");
        }
        if (size == elements.length) {
            grow();
        }
        elements[tail] = item;
        tail = (tail + 1) % elements.length;
        size++;
    }

    /**
     * 出队（FIFO）：移除并返回队头元素，时间复杂度 O(1)。
     */
    @SuppressWarnings("unchecked")
    public T dequeue() {
        if (size == 0) {
            throw new NoSuchElementException("循环队列为空，无法出队");
        }
        T item = (T) elements[head];
        elements[head] = null;
        head = (head + 1) % elements.length;
        size--;
        return item;
    }

    /**
     * 查看队头元素但不移除，时间复杂度 O(1)。
     */
    @SuppressWarnings("unchecked")
    public T peek() {
        if (size == 0) {
            return null;
        }
        return (T) elements[head];
    }

    /**
     * 按“队头 -> 队尾”顺序返回只读快照（不破坏原队列），时间复杂度 O(n)。
     */
    @SuppressWarnings("unchecked")
    public List<T> toList() {
        List<T> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add((T) elements[(head + i) % elements.length]);
        }
        return result;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int capacity() {
        return elements.length;
    }

    public void clear() {
        Arrays.fill(elements, null);
        head = 0;
        tail = 0;
        size = 0;
    }

    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "DispatchCircularQueue (自定义循环数组 FIFO 队列)");
        metrics.put("size", size);
        metrics.put("capacity", elements.length);
        metrics.put("headIndex", head);
        metrics.put("tailIndex", tail);
        metrics.put("frontElement", peek());
        return metrics;
    }

    private void grow() {
        int newCapacity = elements.length << 1;
        Object[] newElements = new Object[newCapacity];
        for (int i = 0; i < size; i++) {
            newElements[i] = elements[(head + i) % elements.length];
        }
        this.elements = newElements;
        this.head = 0;
        this.tail = size;
    }
}
