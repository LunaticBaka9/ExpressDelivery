package com.lunaticbaka.backend.datastructure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * 【数据结构：动态数组（Array）+ 优先队列（二叉最大堆 Max-Heap）】
 *
 * <p>自定义核心数据结构（二）：二叉最大优先队列 / 最大堆（OrderPriorityHeap）
 *
 * <p>设计理由与业务对应：
 * 快递分拨场景中，运单到达顺序与紧急程度并不一致（VIP/加急件、临近最晚送达时间窗的运单必须优先派发）。
 * 底层使用动态数组 {@code DispatchItem[] heap} 按完全二叉树层序存储（父节点 (i-1)/2，左右子节点 2i+1 / 2i+2），
 * 按综合紧急权值维护最大堆性质，并在容量不足时自动 2 倍扩容：
 * - 新运单入队（offer）通过上浮 siftUp 实现 O(log n) 插入；
 * - 调度员提取最紧急运单（poll）通过下沉 siftDown 实现 O(log n) 出队；
 * - 随时查看当前最紧急运单（peek）仅需 O(1)。
 */
public class OrderPriorityHeap {

    /**
     * 堆中存储的待调度运单元素
     */
    public record DispatchItem(
            String waybillNo,
            int priorityLevel,
            int latestMinute,
            double weightKg,
            long createdEpochMillis
    ) {
        public DispatchItem {
            if (waybillNo == null || waybillNo.isBlank()) {
                throw new IllegalArgumentException("运单号不能为空");
            }
            if (priorityLevel < 1 || priorityLevel > 3) {
                throw new IllegalArgumentException("优先级必须在 1~3 之间");
            }
            if (latestMinute < 0) {
                throw new IllegalArgumentException("最晚送达时间窗不能为负数");
            }
            if (weightKg < 0) {
                throw new IllegalArgumentException("货物重量不能为负数");
            }
        }

        /**
         * 计算动态调度优先级评分（分值越高越优先出队）：
         * 1) 优先级权重：加急(3)=3000，重点(2)=2000，普通(1)=1000
         * 2) 时间窗紧迫度：最晚允许时间越早，加分越高
         */
        public double urgencyScore() {
            double priorityScore = priorityLevel * 1000.0;
            double deadlineUrgency = Math.max(0.0, 1440.0 - latestMinute);
            return priorityScore + deadlineUrgency;
        }
    }

    private static final int DEFAULT_CAPACITY = 16;

    private DispatchItem[] heap;
    private int size;

    public OrderPriorityHeap() {
        this(DEFAULT_CAPACITY);
    }

    public OrderPriorityHeap(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("堆初始容量必须大于 0");
        }
        this.heap = new DispatchItem[initialCapacity];
        this.size = 0;
    }

    /**
     * 运单入堆：先检查运单号是否重复，尾插后上浮维护最大堆性质，时间复杂度 O(log n)（去重扫描为 O(n)）
     */
    public void offer(DispatchItem item) {
        if (item == null) {
            throw new IllegalArgumentException("待入队运单不能为空");
        }
        if (contains(item.waybillNo())) {
            throw new IllegalArgumentException("运单已在调度队列中: " + item.waybillNo());
        }
        ensureCapacity(size + 1);
        heap[size] = item;
        siftUp(size);
        size++;
    }

    /**
     * 查看堆顶最紧急运单（不出队），时间复杂度 O(1)
     */
    public DispatchItem peek() {
        if (size == 0) {
            return null;
        }
        return heap[0];
    }

    /**
     * 弹出堆顶最紧急运单并下沉恢复堆序，时间复杂度 O(log n)
     */
    public DispatchItem poll() {
        if (size == 0) {
            throw new NoSuchElementException("调度优先队列为空，无法派单");
        }
        DispatchItem top = heap[0];
        size--;
        heap[0] = heap[size];
        heap[size] = null;
        if (size > 0) {
            siftDown(0);
        }
        return top;
    }

    /**
     * 批量提取前 k 个最紧急运单，时间复杂度 O(k log n)
     */
    public List<DispatchItem> pollTopK(int k) {
        if (k <= 0) {
            return List.of();
        }
        int actual = Math.min(k, size);
        List<DispatchItem> result = new ArrayList<>(actual);
        for (int i = 0; i < actual; i++) {
            result.add(poll());
        }
        return result;
    }

    /**
     * 根据运单号从堆中移除指定任务（如运单取消或被手动提前派发），时间复杂度 O(n)
     */
    public boolean removeByWaybillNo(String waybillNo) {
        if (waybillNo == null || size == 0) {
            return false;
        }
        int targetIdx = -1;
        for (int i = 0; i < size; i++) {
            if (heap[i].waybillNo().equals(waybillNo)) {
                targetIdx = i;
                break;
            }
        }
        if (targetIdx == -1) {
            return false;
        }
        size--;
        if (targetIdx == size) {
            heap[size] = null;
            return true;
        }
        DispatchItem moved = heap[size];
        heap[size] = null;
        heap[targetIdx] = moved;
        siftDown(targetIdx);
        // 如果替换元素未下沉，可能比父节点更大，需尝试上浮
        if (heap[targetIdx] == moved) {
            siftUp(targetIdx);
        }
        return true;
    }

    public boolean contains(String waybillNo) {
        if (waybillNo == null) {
            return false;
        }
        for (int i = 0; i < size; i++) {
            if (heap[i].waybillNo().equals(waybillNo)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 返回按紧急程度降序排列的只读快照（不破坏原堆），时间复杂度 O(n log n)
     */
    public List<DispatchItem> snapshotSorted() {
        OrderPriorityHeap copy = new OrderPriorityHeap(Math.max(size, 1));
        copy.heap = Arrays.copyOf(this.heap, Math.max(this.heap.length, 1));
        copy.size = this.size;
        List<DispatchItem> ordered = new ArrayList<>(size);
        while (!copy.isEmpty()) {
            ordered.add(copy.poll());
        }
        return ordered;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int capacity() {
        return heap.length;
    }

    public void clear() {
        Arrays.fill(heap, 0, size, null);
        size = 0;
    }

    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "OrderPriorityHeap (自定义二叉最大堆)");
        metrics.put("size", size);
        metrics.put("capacity", heap.length);
        metrics.put("topWaybill", size > 0 ? heap[0].waybillNo() : null);
        metrics.put("topScore", size > 0 ? heap[0].urgencyScore() : null);
        return metrics;
    }

    private void siftUp(int idx) {
        while (idx > 0) {
            int parent = (idx - 1) >>> 1;
            if (compare(heap[idx], heap[parent]) <= 0) {
                break;
            }
            swap(idx, parent);
            idx = parent;
        }
    }

    private void siftDown(int idx) {
        int half = size >>> 1;
        while (idx < half) {
            int left = (idx << 1) + 1;
            int right = left + 1;
            int largest = left;
            if (right < size && compare(heap[right], heap[left]) > 0) {
                largest = right;
            }
            if (compare(heap[idx], heap[largest]) >= 0) {
                break;
            }
            swap(idx, largest);
            idx = largest;
        }
    }

    /**
     * 比较规则：先比综合紧急分值（降序），分值相同时先创建时间更早者优先（FIFO）
     */
    private int compare(DispatchItem a, DispatchItem b) {
        int scoreCmp = Double.compare(a.urgencyScore(), b.urgencyScore());
        if (scoreCmp != 0) {
            return scoreCmp;
        }
        return Long.compare(b.createdEpochMillis(), a.createdEpochMillis());
    }

    private void swap(int i, int j) {
        DispatchItem tmp = heap[i];
        heap[i] = heap[j];
        heap[j] = tmp;
    }

    private void ensureCapacity(int minCapacity) {
        if (minCapacity > heap.length) {
            int newCapacity = Math.max(heap.length * 2, minCapacity);
            heap = Arrays.copyOf(heap, newCapacity);
        }
    }
}
