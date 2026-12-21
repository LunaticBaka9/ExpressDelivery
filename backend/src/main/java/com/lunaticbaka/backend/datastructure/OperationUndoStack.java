package com.lunaticbaka.backend.datastructure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * 【数据结构：栈（Stack）——基于动态数组（Array）实现的泛型顺序栈】
 *
 * <p>设计理由与业务对应：
 * 在快递调度与路网运维场景中，管理员经常需要回滚最近一次误操作（如撤销最近一次运单状态流转、
 * 撤销误封路/误通车操作）。这类“后执行的操作最先撤销（LIFO，Last-In-First-Out）”的场景天然契合栈结构。
 * 本类手写基于动态数组 {@code Object[] elements} 的顺序栈，不委托 JDK {@code Stack}/{@code Deque}，
 * 支持自动 2 倍扩容、容量上限保护（防止历史记录无限增长）以及自顶向下的只读快照。
 *
 * <p>时间与空间复杂度：
 * - push(入栈)：均摊 O(1)（触发扩容时 O(n)）
 * - pop(出栈) / peek(查看栈顶)：O(1)
 * - 空间复杂度：O(n)
 */
public class OperationUndoStack<T> {

    private static final int DEFAULT_CAPACITY = 16;
    private static final int DEFAULT_MAX_HISTORY = 200;

    /** 【数据结构：动态数组】顺序存储栈内元素，下标 top-1 指向栈顶 */
    private Object[] elements;
    private int top;
    private final int maxHistory;

    public OperationUndoStack() {
        this(DEFAULT_CAPACITY, DEFAULT_MAX_HISTORY);
    }

    public OperationUndoStack(int initialCapacity, int maxHistory) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("栈初始容量必须大于 0");
        }
        if (maxHistory <= 0) {
            throw new IllegalArgumentException("栈最大历史深度必须大于 0");
        }
        this.elements = new Object[initialCapacity];
        this.top = 0;
        this.maxHistory = maxHistory;
    }

    /**
     * 压栈（LIFO）：将最新操作记录压入栈顶；若超过最大历史深度则淘汰栈底最旧记录。
     */
    public void push(T item) {
        if (item == null) {
            throw new IllegalArgumentException("入栈元素不能为空");
        }
        if (top >= maxHistory) {
            // 淘汰栈底最旧的一条记录，保持有界内存占用
            System.arraycopy(elements, 1, elements, 0, top - 1);
            top--;
            elements[top] = null;
        }
        ensureCapacity(top + 1);
        elements[top++] = item;
    }

    /**
     * 弹栈：移除并返回栈顶最新操作记录（用于执行撤销），时间复杂度 O(1)。
     */
    @SuppressWarnings("unchecked")
    public T pop() {
        if (top == 0) {
            throw new NoSuchElementException("操作撤销栈为空，没有可撤销的记录");
        }
        T item = (T) elements[--top];
        elements[top] = null;
        return item;
    }

    /**
     * 查看栈顶元素但不弹出，时间复杂度 O(1)。
     */
    @SuppressWarnings("unchecked")
    public T peek() {
        if (top == 0) {
            return null;
        }
        return (T) elements[top - 1];
    }

    /**
     * 按“栈顶 -> 栈底”（最近操作优先）顺序返回只读快照，不破坏栈状态，时间复杂度 O(n)。
     */
    @SuppressWarnings("unchecked")
    public List<T> toListTopToBottom() {
        List<T> result = new ArrayList<>(top);
        for (int i = top - 1; i >= 0; i--) {
            result.add((T) elements[i]);
        }
        return result;
    }

    public int size() {
        return top;
    }

    public boolean isEmpty() {
        return top == 0;
    }

    public int capacity() {
        return elements.length;
    }

    public void clear() {
        Arrays.fill(elements, 0, top, null);
        top = 0;
    }

    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "OperationUndoStack (自定义动态数组顺序栈 LIFO)");
        metrics.put("size", top);
        metrics.put("capacity", elements.length);
        metrics.put("maxHistory", maxHistory);
        metrics.put("topElement", peek());
        return metrics;
    }

    private void ensureCapacity(int minCapacity) {
        if (minCapacity > elements.length) {
            int newCapacity = Math.max(elements.length << 1, minCapacity);
            elements = Arrays.copyOf(elements, newCapacity);
        }
    }
}
