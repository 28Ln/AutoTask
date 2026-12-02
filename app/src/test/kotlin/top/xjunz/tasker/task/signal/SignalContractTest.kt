/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * P1-02：SignalHub 三个接口的线上契约测试。
 * 只测纯 Kotlin 的 SignalContract，不启动 Socket、不依赖 Android。
 */

package top.xjunz.tasker.task.signal

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalRequestContractTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses minimal request`() {
        val result = SignalContract.parseRequest("""{"group":"binance","signal":"UP"}""")
        assertTrue(result is SignalContract.ParseResult.Ok)
        val signal = (result as SignalContract.ParseResult.Ok).signal
        assertEquals("binance", signal.group)
        assertEquals("UP", signal.signal)
        assertEquals(null, signal.params)
        assertEquals(null, signal.signal_id)
    }

    @Test
    fun `parses params and idempotency key`() {
        val body = """{"group":"binance","signal":"UP","params":{"symbol":"BTCUSDT","price":68000},"signal_id":"evt-1"}"""
        val signal = (SignalContract.parseRequest(body) as SignalContract.ParseResult.Ok).signal
        assertEquals("evt-1", signal.signal_id)
        assertEquals("""{"symbol":"BTCUSDT","price":68000}""", signal.params.toString())
    }

    @Test
    fun `unknown fields are ignored for forward compatibility`() {
        val result = SignalContract.parseRequest(
            """{"group":"binance","signal":"UP","future_field":true}"""
        )
        assertTrue(result is SignalContract.ParseResult.Ok)
    }

    @Test
    fun `blank group is a missing field error`() {
        val result = SignalContract.parseRequest("""{"group":"  ","signal":"UP"}""")
        assertTrue(result is SignalContract.ParseResult.MissingFields)
        assertEquals(
            "group and signal are required",
            (result as SignalContract.ParseResult.MissingFields).detail
        )
    }

    @Test
    fun `blank signal is a missing field error`() {
        val result = SignalContract.parseRequest("""{"group":"binance","signal":""}""")
        assertTrue(result is SignalContract.ParseResult.MissingFields)
    }

    @Test
    fun `missing required field is bad json`() {
        val result = SignalContract.parseRequest("""{"signal":"UP"}""")
        assertTrue(result is SignalContract.ParseResult.BadJson)
        assertTrue((result as SignalContract.ParseResult.BadJson).detail.contains("group"))
    }

    @Test
    fun `invalid json is bad json`() {
        val result = SignalContract.parseRequest("not json at all")
        assertTrue(result is SignalContract.ParseResult.BadJson)
    }

    @Test
    fun `params must be an object`() {
        val result = SignalContract.parseRequest("""{"group":"binance","signal":"UP","params":[1,2]}""")
        assertTrue(result is SignalContract.ParseResult.BadJson)
    }
}

class SignalResponseContractTest {

    private val json = Json

    @Test
    fun `dispatch status follows the five state priority`() {
        assertEquals("executing", SignalContract.dispatchStatus(1, 1, 1, 1, 1))
        assertEquals("pending_confirm", SignalContract.dispatchStatus(0, 1, 1, 1, 1))
        assertEquals("denied", SignalContract.dispatchStatus(0, 0, 1, 1, 1))
        assertEquals("dropped_busy", SignalContract.dispatchStatus(0, 0, 0, 1, 1))
        assertEquals("deduped", SignalContract.dispatchStatus(0, 0, 0, 0, 1))
        assertEquals("no_task", SignalContract.dispatchStatus(0, 0, 0, 0, 0))
    }

    @Test
    fun `success body carries all counters`() {
        val obj = json.parseToJsonElement(
            SignalContract.dispatchBody(
                admitted = 2,
                queuedForConfirm = 1,
                denied = 0,
                droppedBusy = 0,
                deduped = 3
            )
        ).jsonObject

        assertEquals("true", obj["ok"]!!.jsonPrimitive.content)
        assertEquals("2", obj["dispatched"]!!.jsonPrimitive.content)
        assertEquals("executing", obj["status"]!!.jsonPrimitive.content)
        assertEquals("1", obj["queued"]!!.jsonPrimitive.content)
        assertEquals("0", obj["denied"]!!.jsonPrimitive.content)
        assertEquals("0", obj["dropped_busy"]!!.jsonPrimitive.content)
        assertEquals("3", obj["deduped"]!!.jsonPrimitive.content)
    }

    @Test
    fun `duplicate body is explicit and does not dispatch`() {
        val obj = json.parseToJsonElement(SignalContract.duplicateBody()).jsonObject
        assertEquals("true", obj["ok"]!!.jsonPrimitive.content)
        assertEquals("true", obj["duplicate"]!!.jsonPrimitive.content)
        assertEquals("0", obj["dispatched"]!!.jsonPrimitive.content)
    }

    @Test
    fun `error body keeps the wire error and escapes quotes`() {
        val body = SignalContract.errorBody("bad \"quote\"\nline")
        val obj = json.parseToJsonElement(body).jsonObject
        assertEquals("false", obj["ok"]!!.jsonPrimitive.content)
        assertEquals("bad \"quote\"\nline", obj["error"]!!.jsonPrimitive.content)
    }

    @Test
    fun `executor down body has status field`() {
        val obj = json.parseToJsonElement(SignalContract.executorDownBody()).jsonObject
        assertEquals("false", obj["ok"]!!.jsonPrimitive.content)
        assertEquals("executor_down", obj["error"]!!.jsonPrimitive.content)
        assertEquals("executor_down", obj["status"]!!.jsonPrimitive.content)
    }

    @Test
    fun `poll returns null when no signal`() {
        val obj = json.parseToJsonElement(SignalContract.pollBody(null)).jsonObject
        assertTrue(obj["signal"]!!.jsonPrimitive.content == "null")
    }

    @Test
    fun `poll returns the signal object unchanged`() {
        val signal = """{"group":"binance","signal":"UP","params":{"price":68000}}"""
        val obj = json.parseToJsonElement(SignalContract.pollBody(signal)).jsonObject
        val delivered = obj["signal"]!!.jsonObject
        assertEquals("binance", delivered["group"]!!.jsonPrimitive.content)
        assertEquals("UP", delivered["signal"]!!.jsonPrimitive.content)
    }

    @Test
    fun `healthz without token only exposes ok`() {
        val obj = json.parseToJsonElement(
            SignalContract.healthzBody(false, listOf("binance"), """{"received":9}""")
        ).jsonObject
        assertEquals("true", obj["ok"]!!.jsonPrimitive.content)
        assertFalse(obj.containsKey("groups"))
        assertFalse(obj.containsKey("metrics"))
    }

    @Test
    fun `healthz with token exposes groups and metrics and escapes group names`() {
        val metrics = """{"received":9,"hit":8,"denied":1,"dropped_busy":0,"dropped_queue":0,"duplicate":0,"confirmed":0,"executor_down":0}"""
        val obj = json.parseToJsonElement(
            SignalContract.healthzBody(true, listOf("binance", "ok\"x"), metrics)
        ).jsonObject

        val groups = obj["groups"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("binance", "ok\"x"), groups)
        assertEquals("9", obj["metrics"]!!.jsonObject["received"]!!.jsonPrimitive.content)
    }
}
