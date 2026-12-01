/*
 * Copyright (c) 2026. Fusion project - signal core unit tests.
 *
 * 这组测试针对审计 §9 记录的具体缺陷，每条用例的注释里写明它守住的是哪一条。
 * 跑法：./gradlew :app:testDebugUnitTest
 */

package top.xjunz.tasker.task.signal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingSignalQueueTest {

    /** 审计 P0-4：同一条信号不能被 /poll 取两次（重复下单）。 */
    @Test
    fun `poll consumes once and does not replay`() {
        val q = PendingSignalQueue()
        q.offer("binance", """{"signal":"UP"}""")

        assertEquals("""{"signal":"UP"}""", q.poll("binance"))
        assertNull("第二次 poll 不应再拿到同一条", q.poll("binance"))
    }

    /** 审计 N3：两次 offer 之间没有 poll 时，第一条不能被覆盖掉（漏单）。 */
    @Test
    fun `multiple offers are queued not overwritten`() {
        val q = PendingSignalQueue()
        q.offer("binance", "first")
        q.offer("binance", "second")

        assertEquals("first", q.poll("binance"))
        assertEquals("second", q.poll("binance"))
        assertNull(q.poll("binance"))
    }

    /** FIFO 顺序：先到的先被消费。 */
    @Test
    fun `poll returns in fifo order`() {
        val q = PendingSignalQueue()
        listOf("a", "b", "c").forEach { q.offer("g", it) }

        assertEquals(listOf("a", "b", "c"), (1..3).map { q.poll("g") })
    }

    /** 分组隔离：不同 group 的队列互不干扰。 */
    @Test
    fun `groups are isolated`() {
        val q = PendingSignalQueue()
        q.offer("binance", "up")
        q.offer("other", "down")

        assertEquals("up", q.poll("binance"))
        assertEquals("down", q.poll("other"))
    }

    /** 超容量时淘汰**最旧**的一条，保留最新的（信号有时效性）。 */
    @Test
    fun `overflow evicts oldest and keeps newest`() {
        val q = PendingSignalQueue(capacity = 3)
        assertNull(q.offer("g", "s1"))
        assertNull(q.offer("g", "s2"))
        assertNull(q.offer("g", "s3"))

        val evicted = q.offer("g", "s4")
        assertEquals("最旧的一条应被淘汰", "s1", evicted)
        assertEquals(3, q.size("g"))
        // 剩下的应是 s2 / s3 / s4
        assertEquals(listOf("s2", "s3", "s4"), (1..3).map { q.poll("g") })
    }

    /** 空队列 poll 返回 null，不抛异常。 */
    @Test
    fun `poll on unknown group returns null`() {
        assertNull(PendingSignalQueue().poll("never-seen"))
    }
}

class IdempotencyCacheTest {

    /** 审计 P0-5：同一 signal_id 的首次投递必须放行。 */
    @Test
    fun `first sight is accepted`() {
        assertTrue(IdempotencyCache().tryAccept("sig-1"))
    }

    /** 审计 P0-5：网络重试（同 id）必须被拦截，否则重复下单。 */
    @Test
    fun `duplicate within ttl is rejected`() {
        val cache = IdempotencyCache(ttlMs = 1000, clock = { 0L })
        assertTrue(cache.tryAccept("sig-1"))
        assertFalse("同 id 的重试应被拦截", cache.tryAccept("sig-1"))
    }

    /** 不同 id 互不影响。 */
    @Test
    fun `different ids are independent`() {
        val cache = IdempotencyCache(ttlMs = 1000, clock = { 0L })
        assertTrue(cache.tryAccept("a"))
        assertTrue(cache.tryAccept("b"))
    }

    /** TTL 过期后同 id 视为新信号，允许再次通过。 */
    @Test
    fun `same id after ttl is accepted again`() {
        var now = 0L
        val cache = IdempotencyCache(ttlMs = 1000, clock = { now })
        assertTrue(cache.tryAccept("sig-1"))

        now = 1001L
        assertTrue("TTL 已过，应重新放行", cache.tryAccept("sig-1"))
    }

    /** 容量上限：大量不同 id 涌入时不会无界增长。 */
    @Test
    fun `size is bounded`() {
        var now = 0L
        val cache = IdempotencyCache(ttlMs = 1000, maxEntries = 10, clock = { now })
        repeat(100) {
            now += 1
            cache.tryAccept("id-$it")
        }
        assertTrue("容量应被限制在 maxEntries 附近，实际 ${cache.size()}", cache.size() <= 10)
    }
}

class SignalMetricsTest {

    @Test
    fun `counters expose received hit denied dropped confirmed`() {
        SignalMetrics.reset()
        SignalMetrics.onReceived()
        SignalMetrics.onHit()
        SignalMetrics.onDenied()
        SignalMetrics.onDroppedBusy()
        SignalMetrics.onDroppedQueue()
        SignalMetrics.onDuplicate()
        SignalMetrics.onConfirmed()
        SignalMetrics.onExecutorDown()

        val s = SignalMetrics.snapshot()
        assertEquals(1, s.received)
        assertEquals(1, s.hit)
        assertEquals(1, s.denied)
        assertEquals(1, s.droppedBusy)
        assertEquals(1, s.droppedQueue)
        assertEquals(1, s.duplicate)
        assertEquals(1, s.confirmed)
        assertEquals(1, s.executorDown)
        SignalMetrics.reset()
    }
}

class SignalHttpTest {

    /** D06：缺省 Content-Length 允许空 body。 */
    @Test
    fun `missing content length is allowed`() {
        assertEquals(SignalHttp.BodyCheck.OK, SignalHttp.checkContentLength(null, 64 * 1024))
    }

    /** D06：声明 64KB 是边界内，64KB+1 必须拒绝。 */
    @Test
    fun `size boundary is enforced`() {
        assertEquals(SignalHttp.BodyCheck.OK, SignalHttp.checkContentLength("65536", 65536))
        assertEquals(SignalHttp.BodyCheck.TOO_LARGE, SignalHttp.checkContentLength("65537", 65536))
    }

    /** D06：非法/负数 Content-Length 直接 400，不能按 0 静默继续。 */
    @Test
    fun `invalid content length is rejected`() {
        assertEquals(SignalHttp.BodyCheck.INVALID, SignalHttp.checkContentLength("abc", 65536))
        assertEquals(SignalHttp.BodyCheck.INVALID, SignalHttp.checkContentLength("-1", 65536))
    }

    /** D06：实际 UTF-8 字节数也要校验，防止声明值与多字节 body 不一致。 */
    @Test
    fun `actual utf8 bytes are checked`() {
        assertEquals(SignalHttp.BodyCheck.OK, SignalHttp.checkBodyBytes("abc", 3))
        assertEquals(SignalHttp.BodyCheck.TOO_LARGE, SignalHttp.checkBodyBytes("中文", 3))
    }
}

class GroupSignalGateTest {

    /** D05：同批同组同信号第二次必须被拦截。 */
    @Test
    fun `same group and signal only once in window`() {
        val gate = GroupSignalGate(windowMs = 800, clock = { 100L })
        assertTrue(gate.tryAcquire("binance", "UP"))
        assertFalse("同组同信号第二次应被幂等闸门拦截", gate.tryAcquire("binance", "UP"))
    }

    /** 不同组/不同信号互不影响。 */
    @Test
    fun `different group or signal is independent`() {
        val gate = GroupSignalGate(windowMs = 800, clock = { 100L })
        assertTrue(gate.tryAcquire("binance", "UP"))
        assertTrue(gate.tryAcquire("binance", "DOWN"))
        assertTrue(gate.tryAcquire("okx", "UP"))
    }

    /** 窗口过期后允许再次执行，避免永久封死。 */
    @Test
    fun `window expiry allows next signal`() {
        var now = 100L
        val gate = GroupSignalGate(windowMs = 800, clock = { now })
        assertTrue(gate.tryAcquire("binance", "UP"))
        now = 901L
        assertTrue(gate.tryAcquire("binance", "UP"))
    }
}

class SignalPayloadTest {
    /** 基本解析：signal 字段可读。 */
    @Test
    fun `reads signal name`() {
        val raw = """{"group":"binance","signal":"UP"}"""
        assertEquals("UP", SignalPayload.signalName(raw))
    }

    /**
     * 审计 P1-3：params 后面还有字段时，贪婪正则会吞掉尾部。
     * 这里断言提取结果仍是合法 JSON 且只含 params 的内容。
     */
    @Test
    fun `params followed by other fields is parsed correctly`() {
        val raw = """{"signal":"UP","params":{"amount":5},"timestamp":123}"""
        assertEquals("""{"amount":5}""", SignalPayload.paramsOrWhole(raw))
    }

    /** 嵌套 params：花括号配对必须正确。 */
    @Test
    fun `nested params keep structure`() {
        val raw = """{"signal":"UP","params":{"a":{"b":1},"c":2}}"""
        val params = SignalPayload.paramsOrWhole(raw)
        assertEquals("""{"a":{"b":1},"c":2}""", params)
    }

    /** 无 params 时退回整条 JSON（保持原有对外契约）。 */
    @Test
    fun `no params returns whole payload`() {
        val raw = """{"group":"binance","signal":"UP"}"""
        assertEquals(raw, SignalPayload.paramsOrWhole(raw))
    }

    /** 非法 JSON 不抛异常，返回 null。 */
    @Test
    fun `invalid json returns null`() {
        assertNull(SignalPayload.parse("not json at all"))
        assertNull(SignalPayload.paramsOrWhole("not json"))
    }

    /** params 是数组/字符串时也要能取出来。 */
    @Test
    fun `non object params is returned as text`() {
        val raw = """{"signal":"UP","params":[1,2,3]}"""
        assertEquals("[1,2,3]", SignalPayload.paramsOrWhole(raw))
    }
}

class SignalEventNamesTest {

    /**
     * 审计 N2：这是本组测试存在的核心理由。
     * 原实现的 when 分支止于 23，EVENT_SIGNAL_RECEIVED(24) 落到 else，
     * 导致风控把每条平台信号都记成 `event#24`。
     */
    @Test
    fun `signal received maps to name not event hash`() {
        assertEquals("signalReceived", SignalEventNames.of(SignalEventNames.EVENT_SIGNAL_RECEIVED))
    }

    /** 全部 24 个事件类型都必须有名字，不能落进 else。 */
    @Test
    fun `all known event types are named`() {
        (1..24).forEach { type ->
            val name = SignalEventNames.of(type)
            assertFalse(
                "事件类型 $type 未映射，落到了 else 分支：$name",
                name.startsWith("event#")
            )
        }
    }

    /** 未知类型仍应给出可读占位，而不是崩溃。 */
    @Test
    fun `unknown type falls back to placeholder`() {
        assertEquals("event#999", SignalEventNames.of(999))
        assertEquals("event#-1", SignalEventNames.of(SignalEventNames.EVENT_UNDEFINED))
    }
}
