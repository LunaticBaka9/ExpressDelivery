package com.lunaticbaka.backend.datastructure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【数据结构：动态数组（哈希桶数组）+ 单向链表（拉链法冲突链）+ 哈希表（Hash Table）】
 *
 * <p>自定义核心数据结构（三）：链地址法动态扩容哈希表（WaybillHashTable）
 *
 * <p>设计理由与业务对应：
 * 物流系统中需要根据运单号（或站点编号）进行高频查重与精确检索。
 * 底层采用“动态数组 {@code EntryNode<V>[] table} + 单向链表 {@code EntryNode<V>}”组合结构，
 * 手工实现哈希散列（扰动函数 + 2^k 掩码取模）、拉链法冲突解决与负载因子（0.75）触发的 2 倍 rehash，
 * 保证平均 O(1) 的查找、插入与删除性能，并可实时观测桶利用率与最大冲突链长。
 */
public class WaybillHashTable<V> {

    private static final int DEFAULT_INITIAL_CAPACITY = 16;
    private static final double DEFAULT_LOAD_FACTOR = 0.75;

    /** 【数据结构：单向链表节点】解决哈希冲突的拉链节点，通过 next 指针串接同桶元素 */
    private static class EntryNode<V> {
        final String key;
        final int hash;
        V value;
        EntryNode<V> next;

        EntryNode(String key, int hash, V value, EntryNode<V> next) {
            this.key = key;
            this.hash = hash;
            this.value = value;
            this.next = next;
        }
    }

    /** 【数据结构：数组】底层哈希桶数组（长度始终为 2 的幂次，负载因子超 0.75 时 2 倍扩容） */
    private EntryNode<V>[] table;
    private int size;
    private int threshold;
    private int resizeCount;

    @SuppressWarnings("unchecked")
    public WaybillHashTable(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("哈希表初始容量必须大于 0");
        }
        int cap = nextPowerOfTwo(initialCapacity);
        this.table = (EntryNode<V>[]) new EntryNode[cap];
        this.threshold = Math.max(1, (int) (cap * DEFAULT_LOAD_FACTOR));
        this.size = 0;
        this.resizeCount = 0;
    }

    public WaybillHashTable() {
        this(DEFAULT_INITIAL_CAPACITY);
    }

    /**
     * 插入或更新键值对，平均时间复杂度 O(1)
     */
    public V put(String key, V value) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("哈希键不能为空");
        }
        int h = spreadHash(key);
        int bucketIdx = h & (table.length - 1);

        EntryNode<V> cur = table[bucketIdx];
        while (cur != null) {
            if (cur.hash == h && cur.key.equals(key)) {
                V old = cur.value;
                cur.value = value;
                return old;
            }
            cur = cur.next;
        }

        // 头插法插入冲突链
        table[bucketIdx] = new EntryNode<>(key, h, value, table[bucketIdx]);
        size++;
        if (size > threshold) {
            resize();
        }
        return null;
    }

    /**
     * 按键检索，平均时间复杂度 O(1)
     */
    public V get(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        int h = spreadHash(key);
        int bucketIdx = h & (table.length - 1);
        EntryNode<V> cur = table[bucketIdx];
        while (cur != null) {
            if (cur.hash == h && cur.key.equals(key)) {
                return cur.value;
            }
            cur = cur.next;
        }
        return null;
    }

    public boolean containsKey(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        int h = spreadHash(key);
        int bucketIdx = h & (table.length - 1);
        EntryNode<V> cur = table[bucketIdx];
        while (cur != null) {
            if (cur.hash == h && cur.key.equals(key)) {
                return true;
            }
            cur = cur.next;
        }
        return false;
    }

    /**
     * 按键删除，平均时间复杂度 O(1)
     */
    public V remove(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        int h = spreadHash(key);
        int bucketIdx = h & (table.length - 1);
        EntryNode<V> prev = null;
        EntryNode<V> cur = table[bucketIdx];
        while (cur != null) {
            if (cur.hash == h && cur.key.equals(key)) {
                if (prev == null) {
                    table[bucketIdx] = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                return cur.value;
            }
            prev = cur;
            cur = cur.next;
        }
        return null;
    }

    public List<String> keys() {
        List<String> list = new ArrayList<>(size);
        for (EntryNode<V> bucket : table) {
            EntryNode<V> cur = bucket;
            while (cur != null) {
                list.add(cur.key);
                cur = cur.next;
            }
        }
        return list;
    }

    public List<V> values() {
        List<V> list = new ArrayList<>(size);
        for (EntryNode<V> bucket : table) {
            EntryNode<V> cur = bucket;
            while (cur != null) {
                list.add(cur.value);
                cur = cur.next;
            }
        }
        return list;
    }

    public int size() {
        return size;
    }

    public int bucketCount() {
        return table.length;
    }

    public int getResizeCount() {
        return resizeCount;
    }

    public double loadFactor() {
        return (double) size / table.length;
    }

    @SuppressWarnings("unchecked")
    public void clear() {
        this.table = (EntryNode<V>[]) new EntryNode[DEFAULT_INITIAL_CAPACITY];
        this.threshold = Math.max(1, (int) (DEFAULT_INITIAL_CAPACITY * DEFAULT_LOAD_FACTOR));
        this.size = 0;
        this.resizeCount = 0;
    }

    /**
     * 统计当前哈希表健康度指标（桶使用数、最大链长、冲突率），用于前端可视化与答辩分析
     */
    public Map<String, Object> inspectMetrics() {
        int usedBuckets = 0;
        int maxChainLength = 0;
        int collisionEntries = 0;
        for (EntryNode<V> bucket : table) {
            if (bucket != null) {
                usedBuckets++;
                int chainLen = 0;
                EntryNode<V> cur = bucket;
                while (cur != null) {
                    chainLen++;
                    cur = cur.next;
                }
                if (chainLen > 1) {
                    collisionEntries += (chainLen - 1);
                }
                if (chainLen > maxChainLength) {
                    maxChainLength = chainLen;
                }
            }
        }
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "WaybillHashTable (自定义链地址法动态扩容哈希表)");
        metrics.put("size", size);
        metrics.put("bucketCount", table.length);
        metrics.put("usedBuckets", usedBuckets);
        metrics.put("loadFactor", Math.round(loadFactor() * 1000.0) / 1000.0);
        metrics.put("maxChainLength", maxChainLength);
        metrics.put("collisionEntries", collisionEntries);
        metrics.put("resizeCount", resizeCount);
        return metrics;
    }

    @SuppressWarnings("unchecked")
    private void resize() {
        int newCap = table.length << 1;
        EntryNode<V>[] newTable = (EntryNode<V>[]) new EntryNode[newCap];
        for (EntryNode<V> head : table) {
            EntryNode<V> cur = head;
            while (cur != null) {
                EntryNode<V> next = cur.next;
                int newIdx = cur.hash & (newCap - 1);
                cur.next = newTable[newIdx];
                newTable[newIdx] = cur;
                cur = next;
            }
        }
        this.table = newTable;
        this.threshold = Math.max(1, (int) (newCap * DEFAULT_LOAD_FACTOR));
        this.resizeCount++;
    }

    private static int spreadHash(String key) {
        int h = key.hashCode();
        return h ^ (h >>> 16);
    }

    private static int nextPowerOfTwo(int cap) {
        int n = cap - 1;
        n |= n >>> 1;
        n |= n >>> 2;
        n |= n >>> 4;
        n |= n >>> 8;
        n |= n >>> 16;
        return (n < 1) ? 1 : n + 1;
    }
}
