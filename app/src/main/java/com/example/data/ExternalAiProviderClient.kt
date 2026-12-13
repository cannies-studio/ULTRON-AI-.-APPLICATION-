package com.example.data

import android.graphics.Bitmap
import com.example.BuildConfig
import com.example.core.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

enum class AiProvider(val id: String, val displayName: String, val shortLabel: String) {
    GEMINI_FIREBASE("gemini", "Ultron · Gemini Primary", "Gemini"),
    GEMINI_FLASH("gemini_flash", "Ultron · Gemini Flash", "Gemini Flash"),
    CHATGPT("openai", "ChatGPT (OpenAI GPT-4o Mini)", "ChatGPT"),
    DEEPSEEK("deepseek", "DeepSeek Chat", "DeepSeek"),
    ULTRON_BACKEND("ultron_sse", "Ultron SSE Backend", "Ultron SSE");

    companion object {
        fun safeValueOf(raw: String?): AiProvider =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: GEMINI_FIREBASE
    }
}

class ProviderHttpException(
    val httpCode: Int,
    val providerId: String,
    override val message: String
) : Exception(message)

object ExternalAiProviderClient {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    internal fun isKeyConfigured(value: String, placeholder: String): Boolean {
        val clean = value.trim()
        return clean.isNotBlank() && clean != placeholder
    }

    fun isProviderReady(provider: AiProvider): Boolean = when (provider) {
        AiProvider.GEMINI_FIREBASE, AiProvider.GEMINI_FLASH -> true
        AiProvider.CHATGPT -> isKeyConfigured(BuildConfig.OPENAI_API_KEY, "MY_OPENAI_API_KEY")
        AiProvider.DEEPSEEK -> isKeyConfigured(BuildConfig.DEEPSEEK_API_KEY, "MY_DEEPSEEK_API_KEY")
        AiProvider.ULTRON_BACKEND -> isKeyConfigured(BuildConfig.ULTRON_BACKEND_URL, "MY_ULTRON_BACKEND_URL")
    }

    fun buildOpenAiCompatiblePayload(
        model: String,
        systemPrompt: String,
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        images: List<Bitmap>,
        supportsVision: Boolean
    ): JSONObject {
        val messages = JSONArray()
        messages.put(JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
        })
        historyPairs.takeLast(12).forEach { (sender, text) ->
            messages.put(JSONObject().apply {
                put("role", if (sender == "user") "user" else "assistant")
                put("content", text)
            })
        }

        val userObj = JSONObject().apply {
            put("role", "user")
            if (supportsVision && images.isNotEmpty()) {
                val contentParts = JSONArray()
                contentParts.put(JSONObject().apply {
                    put("type", "text")
                    put("text", userMessage)
                })
                images.take(4).forEach { bmp ->
                    val b64 = ImageUtils.compressToBase64(bmp, 180_000)
                    contentParts.put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", "data:image/jpeg;base64,$b64")
                        })
                    })
                }
                put("content", contentParts)
            } else {
                val finalMsg = if (images.isNotEmpty() && !supportsVision) {
                    "$userMessage\n\n[Note: ${images.size} image(s) attached; analyze context carefully.]"
                } else {
                    userMessage
                }
                put("content", finalMsg)
            }
        }
        messages.put(userObj)

        return JSONObject().apply {
            put("model", model)
            put("stream", true)
            put("messages", messages)
        }
    }

    suspend fun streamBackendSseEndpoint(
        baseUrl: String,
        uid: String,
        personaId: String,
        systemPrompt: String,
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        webSearchEnabled: Boolean,
        onChunk: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank() || cleanBase == "MY_ULTRON_BACKEND_URL") {
            return@withContext Result.failure(IllegalStateException("ULTRON_BACKEND_URL not configured"))
        }
        val endpoint = if (cleanBase.endsWith("/api/ultron/chat")) cleanBase else "$cleanBase/api/ultron/chat"
        try {
            val payload = JSONObject().apply {
                put("uid", uid)
                put("persona", personaId)
                put("systemPrompt", systemPrompt)
                put("message", userMessage)
                put("webSearch", webSearchEnabled)
                put("history", JSONArray().apply {
                    historyPairs.takeLast(12).forEach { (sender, txt) ->
                        put(JSONObject().apply {
                            put("sender", sender)
                            put("text", txt)
                        })
                    }
                })
            }
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "text/event-stream")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        ProviderHttpException(resp.code, AiProvider.ULTRON_BACKEND.id, "Backend HTTP ${resp.code}")
                    )
                }
                val stream = resp.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty SSE stream"))
                val acc = StringBuilder()
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isBlank()) continue
                        val parsedToken = runCatching {
                            val obj = JSONObject(data)
                            obj.optString("delta").ifBlank { obj.optString("text") }
                        }.getOrNull().orEmpty()
                        if (parsedToken.isNotEmpty()) {
                            acc.append(parsedToken)
                            onChunk(acc.toString())
                        }
                    }
                }
                val text = acc.toString()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Empty SSE output"))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun streamChatCompletion(
        provider: AiProvider,
        systemPrompt: String,
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        images: List<Bitmap>,
        onChunk: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val (endpoint, apiKey, model, supportsVision) = when (provider) {
            AiProvider.CHATGPT -> {
                if (!isProviderReady(AiProvider.CHATGPT)) {
                    return@withContext Result.failure(
                        ProviderHttpException(401, provider.id, "OPENAI_API_KEY not configured")
                    )
                }
                Quad("https://api.openai.com/v1/chat/completions", BuildConfig.OPENAI_API_KEY.trim(), "gpt-4o-mini", true)
            }
            AiProvider.DEEPSEEK -> {
                if (!isProviderReady(AiProvider.DEEPSEEK)) {
                    return@withContext Result.failure(
                        ProviderHttpException(401, provider.id, "DEEPSEEK_API_KEY not configured")
                    )
                }
                Quad("https://api.deepseek.com/chat/completions", BuildConfig.DEEPSEEK_API_KEY.trim(), "deepseek-chat", false)
            }
            else -> {
                return@withContext Result.failure(IllegalArgumentException("Use Gemini or SSE handler"))
            }
        }

        try {
            val payload = buildOpenAiCompatiblePayload(
                model = model,
                systemPrompt = systemPrompt,
                historyPairs = historyPairs,
                userMessage = userMessage,
                images = images,
                supportsVision = supportsVision
            )
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    val parsedMsg = runCatching {
                        JSONObject(errBody).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty()
                    return@withContext Result.failure(
                        ProviderHttpException(
                            httpCode = resp.code,
                            providerId = provider.id,
                            message = parsedMsg.ifBlank { "HTTP ${resp.code}" }
                        )
                    )
                }

                val bodyStream = resp.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty response stream"))

                val accumulated = StringBuilder()
                BufferedReader(InputStreamReader(bodyStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isBlank()) continue
                        runCatching {
                            val obj = JSONObject(data)
                            val choices = obj.optJSONArray("choices")
                            if (choices != null && choices.length() > 0) {
                                val delta = choices.getJSONObject(0).optJSONObject("delta")
                                val token = delta?.optString("content").orEmpty()
                                if (token.isNotEmpty()) {
                                    accumulated.append(token)
                                    onChunk(accumulated.toString())
                                }
                            }
                        }
                    }
                }

                val full = accumulated.toString()
                if (full.isBlank()) {
                    Result.failure(IllegalStateException("Provider returned empty output"))
                } else {
                    Result.success(full)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class Quad(
        val endpoint: String,
        val apiKey: String,
        val model: String,
        val supportsVision: Boolean
    )
}
