package com.example.data

import com.example.model.RequestCategory
import com.example.model.UltronPersona
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

enum class ProviderHealthStatus {
    HEALTHY,
    COOLDOWN,
    DISABLED_AUTH
}

data class ProviderRouteTarget(
    val provider: AiProvider,
    val model: String
)

data class ProviderHealthSnapshot(
    val providerId: String,
    val status: ProviderHealthStatus,
    val disabledReason: String = "",
    val cooldownUntilMs: Long = 0L,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val lastLatencyMs: Long = 0L,
    val lastErrorCode: Int = 0
)

data class RouterTelemetryAttempt(
    val provider: String,
    val model: String,
    val category: RequestCategory,
    val persona: UltronPersona,
    val tokensEstimated: Long,
    val latencyMs: Long,
    val success: Boolean,
    val errorCode: Int = 0,
    val errorMessage: String = ""
)

data class SmartRouteSuccess(
    val replyText: String,
    val category: RequestCategory,
    val provider: String,
    val model: String,
    val tokensEstimated: Long,
    val latencyMs: Long,
    val attempts: List<RouterTelemetryAttempt>
)

class UltronSmartRouter(
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
    private val healthCacheMs: Long = 60_000L,
    private val maxRetries: Int = 3,
    private val retryDelayMs: Long = 1_000L,
    private val attemptTimeoutMs: Long = 60_000L
) {
    private data class MutableHealth(
        var status: ProviderHealthStatus = ProviderHealthStatus.HEALTHY,
        var disabledReason: String = "",
        var cooldownUntilMs: Long = 0L,
        var successCount: Int = 0,
        var failureCount: Int = 0,
        var lastLatencyMs: Long = 0L,
        var lastErrorCode: Int = 0
    )

    private val healthMap = linkedMapOf<String, MutableHealth>().apply {
        AiProvider.entries.forEach { put(it.id, MutableHealth()) }
    }

    companion object {
        private val CODING_KEYWORDS = listOf(
            "code", "python", "kotlin", "java", "javascript", "html", "css", "sql",
            "algorithm", "bug", "compile", "function", "class", "loop", "array", "recursion",
            "simulation", "game", "3d", "canvas", "webgl", "script", "react", "api"
        )
        private val REASONING_MATH_KEYWORDS = listOf(
            "solve", "equation", "integral", "derivative", "matrix", "calculus", "algebra",
            "geometry", "trigonometry", "probability", "theorem", "proof", "physics", "numerical",
            "kinematics", "thermodynamics", "calculate", "why does", "derive", "simplify", "x^2"
        )
        private val CREATIVE_KEYWORDS = listOf(
            "essay", "story", "poem", "speech", "debate", "letter", "summarize", "rewrite",
            "creative", "metaphor", "brainstorm", "mnemonics", "dialogue", "presentation"
        )
        private val TRANSIENT_PHRASES = listOf(
            "rate limit", "rate-limit", "too many requests", "quota", "overloaded",
            "unavailable", "model unavailable", "high demand", "resource exhausted",
            "resource_exhausted", "deadline exceeded", "timeout", "502", "503", "504", "429"
        )

        fun estimateTokens(text: String, imageCount: Int = 0): Long {
            val textTokens = (text.length / 4L).coerceAtLeast(1L)
            return textTokens + (imageCount * 258L)
        }

        fun classifyRequest(
            prompt: String,
            imageCount: Int,
            persona: UltronPersona = UltronPersona.FRIENDLY_EXPLAINER
        ): Pair<RequestCategory, Long> {
            val estTokens = estimateTokens(prompt, imageCount)
            if (imageCount > 0) return RequestCategory.VISION to estTokens
            val lower = prompt.lowercase()
            val category = when {
                persona == UltronPersona.CODING_MENTOR || CODING_KEYWORDS.any { it in lower } ->
                    RequestCategory.CODING
                persona == UltronPersona.MATH_TUTOR ||
                    REASONING_MATH_KEYWORDS.any { it in lower } ||
                    Regex("\\d+\\s*[+\\-*/^=]\\s*\\d+").containsMatchIn(lower) ->
                    RequestCategory.REASONING_MATHS
                persona == UltronPersona.ENGLISH_COACH || CREATIVE_KEYWORDS.any { it in lower } ->
                    RequestCategory.CREATIVE
                else -> RequestCategory.GENERAL
            }
            return category to estTokens
        }

        fun orderedChainFor(category: RequestCategory, includeExternalBackend: Boolean = false): List<ProviderRouteTarget> {
            val base = when (category) {
                RequestCategory.VISION -> listOf(
                    ProviderRouteTarget(AiProvider.GEMINI_FIREBASE, "gemini-4-hydrogen"),
                    ProviderRouteTarget(AiProvider.GEMINI_FLASH, "gemini-3.5-flash-lite"),
                    ProviderRouteTarget(AiProvider.CHATGPT, "gpt-4o-mini")
                )
                RequestCategory.CODING -> listOf(
                    ProviderRouteTarget(AiProvider.GEMINI_FIREBASE, "gemini-4-hydrogen"),
                    ProviderRouteTarget(AiProvider.DEEPSEEK, "deepseek-chat"),
                    ProviderRouteTarget(AiProvider.CHATGPT, "gpt-4o-mini"),
                    ProviderRouteTarget(AiProvider.GEMINI_FLASH, "gemini-3.5-flash-lite")
                )
                RequestCategory.REASONING_MATHS -> listOf(
                    ProviderRouteTarget(AiProvider.GEMINI_FIREBASE, "gemini-4-hydrogen"),
                    ProviderRouteTarget(AiProvider.DEEPSEEK, "deepseek-chat"),
                    ProviderRouteTarget(AiProvider.CHATGPT, "gpt-4o-mini"),
                    ProviderRouteTarget(AiProvider.GEMINI_FLASH, "gemini-3.5-flash-lite")
                )
                RequestCategory.CREATIVE -> listOf(
                    ProviderRouteTarget(AiProvider.GEMINI_FIREBASE, "gemini-4-hydrogen"),
                    ProviderRouteTarget(AiProvider.CHATGPT, "gpt-4o-mini"),
                    ProviderRouteTarget(AiProvider.GEMINI_FLASH, "gemini-3.5-flash-lite"),
                    ProviderRouteTarget(AiProvider.DEEPSEEK, "deepseek-chat")
                )
                RequestCategory.GENERAL -> listOf(
                    ProviderRouteTarget(AiProvider.GEMINI_FLASH, "gemini-3.5-flash-lite"),
                    ProviderRouteTarget(AiProvider.GEMINI_FIREBASE, "gemini-4-hydrogen"),
                    ProviderRouteTarget(AiProvider.CHATGPT, "gpt-4o-mini"),
                    ProviderRouteTarget(AiProvider.DEEPSEEK, "deepseek-chat")
                )
            }
            return if (includeExternalBackend) {
                listOf(ProviderRouteTarget(AiProvider.ULTRON_BACKEND, "ultron-sse")) + base
            } else {
                base
            }
        }
    }

    @Synchronized
    fun healthSnapshots(): List<ProviderHealthSnapshot> {
        val now = nowProvider()
        return healthMap.entries.map { (id, state) ->
            val resolvedStatus = when {
                state.status == ProviderHealthStatus.DISABLED_AUTH -> ProviderHealthStatus.DISABLED_AUTH
                state.status == ProviderHealthStatus.COOLDOWN && state.cooldownUntilMs > now -> ProviderHealthStatus.COOLDOWN
                else -> ProviderHealthStatus.HEALTHY
            }
            ProviderHealthSnapshot(
                providerId = id,
                status = resolvedStatus,
                disabledReason = state.disabledReason,
                cooldownUntilMs = state.cooldownUntilMs,
                successCount = state.successCount,
                failureCount = state.failureCount,
                lastLatencyMs = state.lastLatencyMs,
                lastErrorCode = state.lastErrorCode
            )
        }
    }

    @Synchronized
    fun resetHealthForTesting() {
        healthMap.values.forEach {
            it.status = ProviderHealthStatus.HEALTHY
            it.disabledReason = ""
            it.cooldownUntilMs = 0L
            it.successCount = 0
            it.failureCount = 0
            it.lastLatencyMs = 0L
            it.lastErrorCode = 0
        }
    }

    @Synchronized
    private fun isProviderSelectable(providerId: String, now: Long): Boolean {
        val state = healthMap[providerId] ?: return true
        return when (state.status) {
            ProviderHealthStatus.DISABLED_AUTH -> false
            ProviderHealthStatus.COOLDOWN -> {
                if (now >= state.cooldownUntilMs) {
                    state.status = ProviderHealthStatus.HEALTHY
                    state.cooldownUntilMs = 0L
                    true
                } else {
                    false
                }
            }
            ProviderHealthStatus.HEALTHY -> true
        }
    }

    @Synchronized
    private fun markSuccess(providerId: String, latencyMs: Long) {
        val state = healthMap.getOrPut(providerId) { MutableHealth() }
        state.status = ProviderHealthStatus.HEALTHY
        state.cooldownUntilMs = 0L
        state.successCount += 1
        state.lastLatencyMs = latencyMs
    }

    @Synchronized
    private fun markFailure(providerId: String, latencyMs: Long, errorCode: Int, isAuth: Boolean, isTransient: Boolean, msg: String) {
        val state = healthMap.getOrPut(providerId) { MutableHealth() }
        val now = nowProvider()
        state.failureCount += 1
        state.lastLatencyMs = latencyMs
        state.lastErrorCode = errorCode
        when {
            isAuth -> {
                state.status = ProviderHealthStatus.DISABLED_AUTH
                state.disabledReason = msg.take(180)
            }
            isTransient -> {
                state.status = ProviderHealthStatus.COOLDOWN
                state.cooldownUntilMs = now + healthCacheMs
            }
        }
    }

    fun extractHttpErrorCode(t: Throwable): Int {
        if (t is ProviderHttpException) return t.httpCode
        if (t is TimeoutCancellationException || t is RequestTimeoutException) return 504
        if (t is QuotaExceededException) return 429
        val msg = t.message.orEmpty()
        val match = Regex("\\b(401|403|429|500|502|503|504)\\b").find(msg)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun isAuthFailure(t: Throwable, code: Int): Boolean {
        if (code == 401 || code == 403) return true
        val msg = t.message.orEmpty().lowercase()
        return "invalid api key" in msg || "unauthorized" in msg || "forbidden" in msg
    }

    private fun isTransientFailoverError(t: Throwable, code: Int): Boolean {
        if (code in setOf(429, 502, 503, 504)) return true
        if (t is TimeoutCancellationException || t is RequestTimeoutException || t is QuotaExceededException) return true
        if (t is ServerException) return true
        val msg = t.message.orEmpty().lowercase()
        return TRANSIENT_PHRASES.any { it in msg }
    }

    suspend fun routeAndExecute(
        prompt: String,
        imageCount: Int,
        persona: UltronPersona,
        includeExternalBackend: Boolean = false,
        isReadyCheck: (AiProvider) -> Boolean = { ExternalAiProviderClient.isProviderReady(it) },
        executor: suspend (target: ProviderRouteTarget) -> Result<String>
    ): Result<SmartRouteSuccess> {
        val (category, tokensEstimated) = classifyRequest(prompt, imageCount, persona)
        val rawChain = orderedChainFor(category, includeExternalBackend)
        val attempts = mutableListOf<RouterTelemetryAttempt>()

        val eligibleTargets = rawChain.filter { target ->
            isReadyCheck(target.provider) && isProviderSelectable(target.provider.id, nowProvider())
        }.ifEmpty {
            // If all cached cooldowns expired or fallback needed, always keep local Gemini entries eligible unless auth-disabled
            rawChain.filter { target ->
                isReadyCheck(target.provider) &&
                    healthMap[target.provider.id]?.status != ProviderHealthStatus.DISABLED_AUTH
            }
        }

        if (eligibleTargets.isEmpty()) {
            return Result.failure(
                IllegalStateException("Ultron AI is temporarily unavailable. No tokens were charged. Please try again shortly.")
            )
        }

        // Up to maxRetries total attempts per failover pass across healthy providers
        var totalRetryPasses = 0
        for ((idx, target) in eligibleTargets.withIndex()) {
            val started = nowProvider()
            val execResult: Result<String> = try {
                withTimeout(attemptTimeoutMs) { executor(target) }
            } catch (ce: CancellationException) {
                if (ce is TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Result.failure(ce)
                } else {
                    throw ce
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
            val latencyMs = (nowProvider() - started).coerceAtLeast(1L)

            if (execResult.isSuccess) {
                val reply = execResult.getOrThrow().trim()
                if (reply.isNotBlank()) {
                    markSuccess(target.provider.id, latencyMs)
                    attempts.add(
                        RouterTelemetryAttempt(
                            provider = target.provider.id,
                            model = target.model,
                            category = category,
                            persona = persona,
                            tokensEstimated = tokensEstimated,
                            latencyMs = latencyMs,
                            success = true
                        )
                    )
                    return Result.success(
                        SmartRouteSuccess(
                            replyText = reply,
                            category = category,
                            provider = target.provider.id,
                            model = target.model,
                            tokensEstimated = tokensEstimated,
                            latencyMs = latencyMs,
                            attempts = attempts
                        )
                    )
                }
            }

            val err = execResult.exceptionOrNull() ?: IllegalStateException("Empty AI response")
            val code = extractHttpErrorCode(err)
            val isAuth = isAuthFailure(err, code)
            val isTransient = isTransientFailoverError(err, code)

            markFailure(
                providerId = target.provider.id,
                latencyMs = latencyMs,
                errorCode = code,
                isAuth = isAuth,
                isTransient = isTransient || !isAuth,
                msg = err.message.orEmpty()
            )
            attempts.add(
                RouterTelemetryAttempt(
                    provider = target.provider.id,
                    model = target.model,
                    category = category,
                    persona = persona,
                    tokensEstimated = tokensEstimated,
                    latencyMs = latencyMs,
                    success = false,
                    errorCode = code,
                    errorMessage = err.message.orEmpty().take(300)
                )
            )

            val hasNext = idx < eligibleTargets.lastIndex
            if (!hasNext) break

            if (!isAuth && totalRetryPasses < maxRetries) {
                totalRetryPasses += 1
                delayFn(retryDelayMs)
            }
        }

        return Result.failure(
            IllegalStateException("Ultron AI is temporarily busy. No tokens were charged. Please retry in a moment.")
        )
    }
}
