/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.signal

import java.util.concurrent.atomic.AtomicLong

/**
 * 信号服务运行计数（D12）。
 *
 * 只记录“本次进程启动以来”的累计值，不写数据库；需要跨重启保留的是
 * pending 队列与最近信号（D24/D25），不是这些诊断计数。
 */
object SignalMetrics {

    data class Snapshot(
        val received: Long,
        val hit: Long,
        val denied: Long,
        val droppedBusy: Long,
        val droppedQueue: Long,
        val duplicate: Long,
        val confirmed: Long,
        val executorDown: Long,
    ) {
        fun asJson(): String =
            """{"received":$received,"hit":$hit,"denied":$denied,""" +
                """"dropped_busy":$droppedBusy,"dropped_queue":$droppedQueue,""" +
                """"duplicate":$duplicate,"confirmed":$confirmed,""" +
                """"executor_down":$executorDown}"""
    }

    private val received = AtomicLong()
    private val hit = AtomicLong()
    private val denied = AtomicLong()
    private val droppedBusy = AtomicLong()
    private val droppedQueue = AtomicLong()
    private val duplicate = AtomicLong()
    private val confirmed = AtomicLong()
    private val executorDown = AtomicLong()

    fun onReceived() = received.incrementAndGet()
    fun onHit(count: Int = 1) = hit.addAndGet(count.toLong().coerceAtLeast(0))
    fun onDenied() = denied.incrementAndGet()
    fun onDroppedBusy() = droppedBusy.incrementAndGet()
    fun onDroppedQueue() = droppedQueue.incrementAndGet()
    fun onDuplicate() = duplicate.incrementAndGet()
    fun onConfirmed() = confirmed.incrementAndGet()
    fun onExecutorDown() = executorDown.incrementAndGet()

    fun snapshot() = Snapshot(
        received = received.get(),
        hit = hit.get(),
        denied = denied.get(),
        droppedBusy = droppedBusy.get(),
        droppedQueue = droppedQueue.get(),
        duplicate = duplicate.get(),
        confirmed = confirmed.get(),
        executorDown = executorDown.get(),
    )

    fun reset() {
        received.set(0)
        hit.set(0)
        denied.set(0)
        droppedBusy.set(0)
        droppedQueue.set(0)
        duplicate.set(0)
        confirmed.set(0)
        executorDown.set(0)
    }
}
