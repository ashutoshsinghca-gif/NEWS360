package com.news360.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Url

/** Fetches any RSS/Atom URL. The base URL given to Retrofit is a placeholder; @Url overrides it. */
interface FeedApi {
    @Headers("Accept: application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5")
    @GET
    suspend fun get(@Url url: String): Response<ResponseBody>
}

/** OpenAI-compatible chat-completions endpoint (works with OpenAI, Azure-compatible gateways, Ollama, LM Studio, vLLM…). */
interface LlmApi {
    @POST
    suspend fun chat(
        @Url url: String,
        @Header("Authorization") auth: String,
        @Body body: ChatRequest,
    ): ChatResponse
}

@Serializable
data class ChatMessage(val role: String, val content: String)

@Serializable
data class ChatRequest(val model: String, val messages: List<ChatMessage>)

@Serializable
data class ChatChoice(val message: ChatMessage)

@Serializable
data class ChatResponse(val choices: List<ChatChoice> = emptyList())

/** JSON the model is asked to return for a summary. */
@Serializable
data class LlmSummary(
    val short: String = "",
    val long: String = "",
    val facts: List<String> = emptyList(),
    val background: String? = null,
    val limitation: String? = null,
)

@Serializable
data class LlmTranslation(
    val title: String = "",
    val short: String = "",
)

class FeedFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
