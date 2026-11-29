/*
 * Copyright (c) 2026. Fusion project - LLM client for decision applets.
 */

package top.xjunz.tasker.task.llm

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.xjunz.tasker.core.AppConfig

/**
 * OpenAI 兼容的 LLM 客户端。支持任何实现了 /chat/completions 协议的服务端，
 * 包括云端（OpenAI、DeepSeek、通义等）与本地 Ollama；默认端点由 AppConfig 提供。
 *
 * @author fusion 2026/11/1
 */
object LlmClient {

    @Serializable
    data class LlmConfig(
        val baseUrl: String = AppConfig.Llm.DEFAULT_BASE_URL,
        val model: String = AppConfig.Llm.DEFAULT_MODEL,
        val apiKey: String = "",
        val temperature: Double = AppConfig.Llm.DEFAULT_TEMPERATURE,
        val maxTokens: Int = AppConfig.Llm.DEFAULT_MAX_TOKENS,
    )

    @Serializable
    data class ChatMessage(
        val role: String,
        val content: String,
        /** OpenAI 兼容的多模态 image_url 部分；纯文本消息时为 null */
        val imageUrl: String? = null,
    )

    @Serializable
    private data class ChatCompletionRequest(
        val model: String,
        val messages: List<WireMessage>,
        val temperature: Double,
        val max_tokens: Int,
        val stream: Boolean = false,
    )

    /** 线上协议消息：content 为字符串，或多模态时为 [text + image_url] 数组 */
    @Serializable
    private data class WireMessage(
        val role: String,
        val content: List<ContentPart>,
    )

    @Serializable
    private data class ContentPart(
        val type: String,
        val text: String? = null,
        val image_url: ImageUrl? = null,
    )

    @Serializable
    private data class ImageUrl(val url: String)

    @Serializable
    private data class ChatCompletionResponse(
        val choices: List<Choice> = emptyList(),
    )

    @Serializable
    private data class Choice(
        val message: ResponseMessage? = null,
    )

    @Serializable
    private data class ResponseMessage(
        val role: String = "assistant",
        val content: String = "",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client by lazy {
        HttpClient(CIO) {
            install(HttpTimeout) {
                requestTimeoutMillis = 120_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 120_000
            }
        }
    }

    /**
     * 发送对话请求（挂起函数）。多模态消息通过 [ChatMessage.imageUrl] 携带 data URL（base64）。
     * 返回模型文本输出；HTTP 非 2xx 或空回复时抛 [IllegalStateException]。
     */
    suspend fun chat(messages: List<ChatMessage>, config: LlmConfig): String {
        val wire = messages.map { m ->
            if (m.imageUrl == null) {
                WireMessage(m.role, listOf(ContentPart(type = "text", text = m.content)))
            } else {
                WireMessage(
                    m.role, listOf(
                        ContentPart(type = "text", text = m.content),
                        ContentPart(type = "image_url", image_url = ImageUrl(m.imageUrl))
                    )
                )
            }
        }
        val request = ChatCompletionRequest(
            model = config.model,
            messages = wire,
            temperature = config.temperature,
            max_tokens = config.maxTokens,
        )
        val response = client.post(config.baseUrl.trimEnd('/') + "/chat/completions") {
            contentType(ContentType.Application.Json)
            if (config.apiKey.isNotBlank()) {
                header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            }
            setBody(json.encodeToString(ChatCompletionRequest.serializer(), request))
        }
        if (!response.status.value.let { it in 200..299 }) {
            throw IllegalStateException("LLM HTTP ${response.status.value}: ${response.bodyAsText().take(300)}")
        }
        val body = response.body<ChatCompletionResponse>()
        val content = body.choices.firstOrNull()?.message?.content
        require(!content.isNullOrBlank()) { "LLM returned empty content" }
        return content
    }

    fun close() {
        client.close()
    }
}
