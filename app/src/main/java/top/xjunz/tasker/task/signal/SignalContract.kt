/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * SignalHub 的纯 Kotlin 契约层：请求解析、响应构造、状态码/错误码映射。
 * 这里**禁止** import 任何 android.*，否则契约测试又会变成只能跑真机。
 */

package top.xjunz.tasker.task.signal

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * POST /signal 的请求体。
 *
 * 字段名就是线上字段名，不做驼峰转换；[signal_id] 是幂等键，缺省表示不参与去重。
 */
@Serializable
data class IncomingSignal(
    val group: String,
    val signal: String,
    val params: JsonObject? = null,
    val signal_id: String? = null,
)

/**
 * SignalHub 三个接口的线上契约。
 *
 * 说明：
 * - 这里只做**字符串层**的请求/响应，不碰 Socket、Preferences、Service；
 * - 响应字段顺序与旧实现保持一致，避免客户端做脆弱字符串匹配；
 * - 错误体统一为 `{"ok":false,"error":"..."}`，执行器不可用额外带 `status`。
 */
object SignalContract {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    sealed class ParseResult {
        data class Ok(val signal: IncomingSignal) : ParseResult()
        data class BadJson(val detail: String) : ParseResult()
        data class MissingFields(val detail: String) : ParseResult()
    }

    /** 解析请求；缺字段/空字段与旧实现保持同样的 400 语义。 */
    fun parseRequest(body: String): ParseResult {
        val signal = try {
            json.decodeFromString(IncomingSignal.serializer(), body)
        } catch (t: Throwable) {
            return ParseResult.BadJson(t.message?.take(120) ?: "invalid json")
        }
        if (signal.group.isBlank() || signal.signal.isBlank()) {
            return ParseResult.MissingFields("group and signal are required")
        }
        return ParseResult.Ok(signal)
    }

    /**
     * 三态/五态映射：执行中、待确认、被拒、忙时丢弃、幂等去重、没命中。
     * 这个顺序与 [SignalHub.handlePostSignal] 的原实现一致。
     */
    fun dispatchStatus(
        admitted: Int,
        queuedForConfirm: Int,
        denied: Int,
        droppedBusy: Int,
        deduped: Int,
    ): String = when {
        admitted > 0 -> "executing"
        queuedForConfirm > 0 -> "pending_confirm"
        denied > 0 -> "denied"
        droppedBusy > 0 -> "dropped_busy"
        deduped > 0 -> "deduped"
        else -> "no_task"
    }

    fun dispatchBody(
        admitted: Int,
        queuedForConfirm: Int,
        denied: Int,
        droppedBusy: Int,
        deduped: Int,
    ): String {
        val status = dispatchStatus(admitted, queuedForConfirm, denied, droppedBusy, deduped)
        return """{"ok":true,"dispatched":$admitted,"status":"$status","queued":$queuedForConfirm,"denied":$denied,"dropped_busy":$droppedBusy,"deduped":$deduped}"""
    }

    /** 同一 signal_id 在 TTL 内重试：明确告诉调用方“已受理过”，不重复执行。 */
    fun duplicateBody(): String = """{"ok":true,"duplicate":true,"dispatched":0}"""

    /** 错误体；[extras] 用于 `executor_down` 这类需要额外字段的响应。 */
    fun errorBody(error: String, extras: Map<String, String> = emptyMap()): String {
        val fields = mutableListOf<String>()
        fields += "\"ok\":false"
        fields += "\"error\":${JsonPrimitive(error)}"
        extras.forEach { (key, value) ->
            fields += "${JsonPrimitive(key)}:${JsonPrimitive(value)}"
        }
        return "{${fields.joinToString(",")}}"
    }

    fun executorDownBody(): String =
        errorBody("executor_down", mapOf("status" to "executor_down"))

    /** /poll 的响应：有信号返回对象，没有返回 null。 */
    fun pollBody(signalJson: String?): String =
        if (signalJson == null) """{"signal":null}""" else """{"signal":$signalJson}"""

    /** /healthz：未授权只暴露 ok；授权后带分组与计数。 */
    fun healthzBody(authorized: Boolean, groups: List<String>, metricsJson: String): String {
        if (!authorized) return """{"ok":true}"""
        val groupArray = groups.joinToString(",") { JsonPrimitive(it).toString() }
        return """{"ok":true,"groups":[$groupArray],"metrics":$metricsJson}"""
    }
}
