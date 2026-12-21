package com.lunaticbaka.backend.datastructure;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 栈（OperationUndoStack）与队列（DispatchCircularQueue）单元测试：
 * 覆盖空结构异常、LIFO/FIFO 语义、扩容与环形回绕。
 */
class StackAndQueueTest {

    @Test
    void testUndoStackLifoAndCapacityGrowth() {
        OperationUndoStack<String> stack = new OperationUndoStack<>(2, 10);
        assertTrue(stack.isEmpty());
        assertNull(stack.peek());
        assertThrows(NoSuchElementException.class, stack::pop);
        assertThrows(IllegalArgumentException.class, () -> stack.push(null));

        stack.push("A");
        stack.push("B");
        stack.push("C"); // 触发扩容
        assertEquals(3, stack.size());
        assertTrue(stack.capacity() >= 4);
        assertEquals("C", stack.peek());
        assertEquals(List.of("C", "B", "A"), stack.toListTopToBottom());

        // LIFO：最后压入的最先弹出
        assertEquals("C", stack.pop());
        assertEquals("B", stack.pop());
        assertEquals("A", stack.pop());
        assertTrue(stack.isEmpty());
    }

    @Test
    void testUndoStackBoundedHistoryEvictsOldest() {
        OperationUndoStack<Integer> stack = new OperationUndoStack<>(2, 3);
        stack.push(1);
        stack.push(2);
        stack.push(3);
        stack.push(4); // 超过最大深度 3，淘汰最旧的 1
        assertEquals(3, stack.size());
        assertEquals(List.of(4, 3, 2), stack.toListTopToBottom());
    }

    @Test
    void testCircularQueueFifoAndWrapAround() {
        DispatchCircularQueue<Integer> queue = new DispatchCircularQueue<>(2);
        assertTrue(queue.isEmpty());
        assertNull(queue.peek());
        assertThrows(NoSuchElementException.class, queue::dequeue);

        queue.enqueue(1);
        queue.enqueue(2);
        // 取出后再入队，触发 head/tail 环形回绕
        assertEquals(1, queue.dequeue());
        queue.enqueue(3);
        queue.enqueue(4); // 触发扩容
        assertEquals(3, queue.size());
        assertEquals(List.of(2, 3, 4), queue.toList());
        assertEquals(2, queue.peek());
        assertEquals(2, queue.dequeue());
        assertEquals(3, queue.dequeue());
        assertEquals(4, queue.dequeue());
        assertTrue(queue.isEmpty());
    }

    @Test
    void testCircularQueueRejectsNull() {
        DispatchCircularQueue<String> queue = new DispatchCircularQueue<>();
        assertThrows(IllegalArgumentException.class, () -> queue.enqueue(null));
        assertThrows(IllegalArgumentException.class, () -> new DispatchCircularQueue<>(0));
    }
}
