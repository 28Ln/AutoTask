/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.risk

/**
 * 待确认队列（纯 Kotlin，可 JVM 单测）。
 *
 * D04：确认必须逐条，不允许一个分组共用 notification id / PendingIntent，
 * 更不允许一次点按放行整组。这里给每条入队信号分配稳定 id，队列只负责
 * 保存、过期清理、按 id 取出；通知与执行由 [SignalHub] 驱动。
 *
 * 语义：
 * - 每组最多 [capacity] 条；超限淘汰最旧一条并返回给调用方撤通知；
 * - [ttlMs] 到期后不再出现在 snapshot/remove 中；
 * - id 在进程内单调递增，作为 notification id 与 PendingIntent requestCode。
 */
class ConfirmQueue<T>(
    private val capacity: Int = 10,
    private val ttlMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    init {
        require(capacity > 0) { "capacity must be positive" }
        require(ttlMs > 0) { "ttlMs must be positive" }
    }

    data class Entry<T>(
        val id: Long,
        val group: String,
        val value: T,
        val queuedAt: Long,
    )

    data class Offer<T>(val entry: Entry<T>, val evicted: Entry<T>?)

    private val queues = HashMap<String, ArrayDeque<Entry<T>>>()
    private var nextId = 1L

    @Synchronized
    fun add(group: String, value: T): Offer<T> {
        val now = clock()
        purgeExpired(now)
        val deque = queues.getOrPut(group) { ArrayDeque() }
        val evicted = if (deque.size >= capacity) deque.removeFirst() else null
        val entry = Entry(nextId++, group, value, now)
        deque.addLast(entry)
        return Offer(entry, evicted)
    }

    /** 当前未过期条目，按入队时间升序。 */
    @Synchronized
    fun snapshot(): List<Entry<T>> {
        purgeExpired(clock())
        return queues.values.flatMap { it.toList() }.sortedBy { it.queuedAt }
    }

    /** 按 id 取出一条并移除；不存在/已过期返回 null。 */
    @Synchronized
    fun remove(id: Long): Entry<T>? {
        purgeExpired(clock())
        val groupIterator = queues.iterator()
        while (groupIterator.hasNext()) {
            val (group, deque) = groupIterator.next()
            val entry = deque.firstOrNull { it.id == id }
            if (entry != null) {
                deque.remove(entry)
                if (deque.isEmpty()) groupIterator.remove()
                return entry
            }
            if (deque.isEmpty()) groupIterator.remove()
        }
        return null
    }

    @Synchronized
    fun size(): Int {
        purgeExpired(clock())
        return queues.values.sumOf { it.size }
    }

    private fun purgeExpired(now: Long) {
        val iterator = queues.iterator()
        while (iterator.hasNext()) {
            val deque = iterator.next().value
            while (deque.isNotEmpty() && now - deque.first().queuedAt >= ttlMs) {
                deque.removeFirst()
            }
            if (deque.isEmpty()) iterator.remove()
        }
    }
}
