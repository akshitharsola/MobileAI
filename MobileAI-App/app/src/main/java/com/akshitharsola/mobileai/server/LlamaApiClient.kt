package com.akshitharsola.mobileai.server

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatCompletionResult(
    val content: String,
    val promptTokens: Int,
    val predictedTokens: Int,
    val promptPerSecond: Double,
    val predictedPerSecond: Double,
    val promptMs: Double,
    val predictedMs: Double,
)

object LlamaApiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val healthClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    private val inferenceClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun checkHealth(port: Int): Int = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("http://127.0.0.1:$port/health")
                .get()
                .build()
            healthClient.newCall(req).execute().use { resp ->
                resp.code
            }
        } catch (_: Exception) {
            -1
        }
    }

    suspend fun listModels(port: Int): List<String> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("http://127.0.0.1:$port/v1/models")
                .get()
                .build()
            healthClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val raw = resp.body?.string().orEmpty()
                val data = JSONObject(raw).optJSONArray("data") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val id = data.optJSONObject(i)?.optString("id").orEmpty()
                        if (id.isNotBlank()) add(id)
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun sendTestPrompt(
        port: Int,
        prompt: String,
        maxTokens: Int = 256,
        model: String? = null,
    ): Result<ChatCompletionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bodyJson = JSONObject().apply {
                if (!model.isNullOrBlank()) {
                    put("model", model)
                }
                put(
                    "messages",
                    JSONArray().put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        },
                    ),
                )
                put("max_tokens", maxTokens)
                put("temperature", 0.7)
                put("stream", false)
            }

            val req = Request.Builder()
                .url("http://127.0.0.1:$port/v1/chat/completions")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            inferenceClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: $rawBody")
                }

                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val content = choices
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()

                val timings = json.optJSONObject("timings")
                ChatCompletionResult(
                    content = content.ifEmpty { "(empty response)" },
                    promptTokens = timings?.optInt("prompt_n", 0) ?: 0,
                    predictedTokens = timings?.optInt("predicted_n", 0) ?: 0,
                    promptPerSecond = timings?.optDouble("prompt_per_second", 0.0) ?: 0.0,
                    predictedPerSecond = timings?.optDouble("predicted_per_second", 0.0) ?: 0.0,
                    promptMs = timings?.optDouble("prompt_ms", 0.0) ?: 0.0,
                    predictedMs = timings?.optDouble("predicted_ms", 0.0) ?: 0.0,
                )
            }
        }
    }
}
