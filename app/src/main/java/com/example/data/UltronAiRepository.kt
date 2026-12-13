package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.core.ImageUtils
import com.example.model.UltronPersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "UltronAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class IdOcrResult(
    val extractedName: String,
    val extractedSchool: String,
    val extractedIdNumber: String,
    val isAadhaarDetected: Boolean,
    val matchSummary: String,
    val looksValidStudentOrStaffId: Boolean
)

data class GeneratedFlashcard(
    val front: String,
    val back: String,
    val hint: String,
    val box: Int = 1,
    val known: Boolean = false
)

data class GeneratedQuizQuestion(
    val type: String, // MCQ, OBJECTIVE, SUBJECTIVE
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String
)

data class GeneratedSyllabusTopic(
    val title: String,
    val summary: String,
    val practiceQuestion: String,
    val completed: Boolean = false
)

data class GeneratedSyllabusChapter(
    val chapterTitle: String,
    val topics: List<GeneratedSyllabusTopic>
)

data class DiagramSpec(
    val title: String,
    val diagramType: String, // FLOWCHART, GRAPH, CYCLE
    val nodes: List<String>,
    val equationLabel: String,
    val points: List<Pair<Float, Float>>
)

data class GeneratedStudyBlock(
    val title: String,
    val technique: String,
    val focusMinutes: Int,
    val breakMinutes: Int,
    val goalNote: String
)

data class GeneratedStudyTimerPlan(
    val planTitle: String,
    val totalMinutes: Int,
    val blocks: List<GeneratedStudyBlock>
)

class UltronAiRepository {

    val router: UltronSmartRouter = UltronSmartRouter()

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = systemInstructionText?.let { content { text(it) } }
    )

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val idOcrSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "extractedName" to Schema.string("Full name visible on the ID card, or empty string"),
                "extractedSchool" to Schema.string("School or institution name visible on the card, or empty string"),
                "extractedIdNumber" to Schema.string("Student/Employee ID number visible on the card, or empty string"),
                "isAadhaarDetected" to Schema.boolean("True if the document is an Aadhaar card or government national ID instead of a school/college ID"),
                "looksValidStudentOrStaffId" to Schema.boolean("True if it appears to be a school/college/institution ID card"),
                "matchSummary" to Schema.string("Short verification note comparing the card against expected name and school")
            )
        )
    }

    private val flashcardsSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "deckTitle" to Schema.string("Concise title for the deck"),
                "subject" to Schema.string("Academic subject"),
                "cards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "front" to Schema.string("Question or term"),
                            "back" to Schema.string("Concise accurate answer"),
                            "hint" to Schema.string("Short memory cue")
                        )
                    )
                )
            )
        )
    }

    private val quizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "quizTitle" to Schema.string("Title of the quiz"),
                "subject" to Schema.string("Academic subject"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(listOf("MCQ", "OBJECTIVE", "SUBJECTIVE")),
                            "prompt" to Schema.string("Question prompt"),
                            "options" to Schema.array(Schema.string(), description = "4 options for MCQ, empty for subjective"),
                            "correctAnswer" to Schema.string("Exact correct option or model answer"),
                            "explanation" to Schema.string("Clear step-by-step explanation")
                        )
                    )
                )
            )
        )
    }

    private val syllabusSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "syllabusTitle" to Schema.string("Title of the scanned syllabus"),
                "subject" to Schema.string("Main subject"),
                "chapters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "chapterTitle" to Schema.string("Chapter or unit name"),
                            "topics" to Schema.array(
                                items = Schema.obj(
                                    properties = mapOf(
                                        "title" to Schema.string("Topic title"),
                                        "summary" to Schema.string("Concise high-yield revision summary"),
                                        "practiceQuestion" to Schema.string("One practice question")
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
    }

    private val diagramSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Diagram or graph title"),
                "diagramType" to Schema.enumeration(listOf("FLOWCHART", "GRAPH", "CYCLE")),
                "nodes" to Schema.array(Schema.string(), description = "4 to 6 ordered labels for flowchart/cycle"),
                "equationLabel" to Schema.string("Equation or relationship summary"),
                "xValues" to Schema.array(Schema.double(), description = "Up to 15 x-coordinates for GRAPH"),
                "yValues" to Schema.array(Schema.double(), description = "Corresponding y-coordinates for GRAPH")
            )
        )
    }

    private val studyTimerSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "planTitle" to Schema.string("Short title for this study session plan"),
                "totalMinutes" to Schema.integer("Total study plan duration in minutes"),
                "blocks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string("Specific study block focus topic"),
                            "technique" to Schema.string("Study method such as Pomodoro, Deep Work, Active Recall, or Practice Set"),
                            "focusMinutes" to Schema.integer("Focus timer minutes between 10 and 90"),
                            "breakMinutes" to Schema.integer("Break timer minutes between 3 and 20"),
                            "goalNote" to Schema.string("Actionable milestone to finish during this timer block")
                        )
                    )
                )
            )
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        uid: String,
        persona: UltronPersona,
        systemPrompt: String,
        history: List<Content>,
        historyPairs: List<Pair<String, String>> = emptyList(),
        userMessage: String,
        images: List<Bitmap>,
        webSearchEnabled: Boolean = false,
        onChunk: (String) -> Unit
    ): Result<SmartRouteSuccess> {
        val includeBackend = ExternalAiProviderClient.isProviderReady(AiProvider.ULTRON_BACKEND)
        val scaledImages = images.take(4).map { ImageUtils.scaleDown(it, 960) }
        return router.routeAndExecute(
            prompt = userMessage,
            imageCount = scaledImages.size,
            persona = persona,
            includeExternalBackend = includeBackend
        ) { target ->
            when (target.provider) {
                AiProvider.ULTRON_BACKEND -> {
                    ExternalAiProviderClient.streamBackendSseEndpoint(
                        baseUrl = BuildConfig.ULTRON_BACKEND_URL,
                        uid = uid,
                        personaId = persona.id,
                        systemPrompt = systemPrompt,
                        historyPairs = historyPairs,
                        userMessage = userMessage,
                        webSearchEnabled = webSearchEnabled,
                        onChunk = { partial -> onChunk(partial) }
                    )
                }
                AiProvider.CHATGPT, AiProvider.DEEPSEEK -> {
                    ExternalAiProviderClient.streamChatCompletion(
                        provider = target.provider,
                        systemPrompt = systemPrompt,
                        historyPairs = historyPairs,
                        userMessage = userMessage,
                        images = scaledImages,
                        onChunk = { partial -> onChunk(partial) }
                    )
                }
                AiProvider.GEMINI_FIREBASE, AiProvider.GEMINI_FLASH -> {
                    try {
                        val level = if (target.provider == AiProvider.GEMINI_FIREBASE) ThinkingLevel.LOW else ThinkingLevel.MINIMAL
                        val model = buildTextModel(target.model, level, systemPrompt)
                        val userContent = content("user") {
                            scaledImages.forEach { bmp -> image(bmp) }
                            text(userMessage)
                        }
                        val chat = model.startChat(history = history)
                        val acc = StringBuilder()
                        chat.sendMessageStream(userContent).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                acc.append(delta)
                                onChunk(acc.toString())
                            }
                        }
                        val text = acc.toString()
                        if (text.isBlank()) {
                            Result.failure(IllegalStateException("Empty response from primary model"))
                        } else {
                            Result.success(text)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
            }
        }
    }

    suspend fun generateEducationalImage(prompt: String): Result<Bitmap> {
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = imageModel.generateContent(
                    "Clean, accurate educational diagram/illustration without clutter: $prompt"
                )
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) Result.success(bitmap)
            else Result.failure(IllegalStateException("No image returned by Gemini image model."))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Image generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateDiagramSpec(topicOrEquation: String): Result<DiagramSpec> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, diagramSchema, 4096)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, diagramSchema, 4096)
            val prompt = content {
                text(
                    "Generate a structured visual diagram or 2D equation plot for: $topicOrEquation. " +
                        "If it's a mathematical equation or function, set diagramType=GRAPH and provide 11 to 15 accurate (xValues, yValues). " +
                        "Otherwise use FLOWCHART or CYCLE with 4 to 6 concise node labels."
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            val obj = JSONObject(jsonStr)
            val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
            val nodes = (0 until nodesArr.length()).map { nodesArr.getString(it) }
            val xs = obj.optJSONArray("xValues") ?: JSONArray()
            val ys = obj.optJSONArray("yValues") ?: JSONArray()
            val count = minOf(xs.length(), ys.length())
            val points = (0 until count).map { i -> xs.getDouble(i).toFloat() to ys.getDouble(i).toFloat() }
            Result.success(
                DiagramSpec(
                    title = obj.optString("title", "Diagram"),
                    diagramType = obj.optString("diagramType", "FLOWCHART"),
                    nodes = nodes,
                    equationLabel = obj.optString("equationLabel", ""),
                    points = points
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Diagram spec failed", e)
            Result.failure(e)
        }
    }

    suspend fun ocrIdCard(
        bitmap: Bitmap,
        expectedName: String,
        expectedSchool: String,
        expectedId: String
    ): Result<IdOcrResult> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, idOcrSchema, 4096)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, idOcrSchema, 4096)
            val prompt = content {
                image(ImageUtils.scaleDown(bitmap, 960))
                text(
                    "Inspect this uploaded ID card image for school verification. " +
                        "Check carefully if it is an Aadhaar card (reject if so by setting isAadhaarDetected=true). " +
                        "Extract the printed name, school/college name, and ID number, and compare against expected: " +
                        "name='$expectedName', school='$expectedSchool', roll/id='$expectedId'."
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            val obj = JSONObject(jsonStr)
            Result.success(
                IdOcrResult(
                    extractedName = obj.optString("extractedName", ""),
                    extractedSchool = obj.optString("extractedSchool", ""),
                    extractedIdNumber = obj.optString("extractedIdNumber", ""),
                    isAadhaarDetected = obj.optBoolean("isAadhaarDetected", false),
                    looksValidStudentOrStaffId = obj.optBoolean("looksValidStudentOrStaffId", false),
                    matchSummary = obj.optString("matchSummary", "")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ID OCR failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFlashcards(
        sourceText: String,
        images: List<Bitmap>,
        language: String
    ): Result<Triple<String, String, List<GeneratedFlashcard>>> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, flashcardsSchema, 6144)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, flashcardsSchema, 6144)
            val prompt = content {
                images.take(4).forEach { image(ImageUtils.scaleDown(it, 960)) }
                text(
                    "Extract key concepts and create 6 to 10 high-yield active-recall flashcards in $language. " +
                        "Source material: $sourceText"
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            val obj = JSONObject(jsonStr)
            val arr = obj.optJSONArray("cards") ?: JSONArray()
            val cards = (0 until arr.length()).map { i ->
                val c = arr.getJSONObject(i)
                GeneratedFlashcard(
                    front = c.optString("front"),
                    back = c.optString("back"),
                    hint = c.optString("hint")
                )
            }
            Result.success(Triple(obj.optString("deckTitle", "Study Deck"), obj.optString("subject", "General"), cards))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Flashcards generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateQuiz(
        sourceText: String,
        difficulty: String,
        images: List<Bitmap>,
        language: String
    ): Result<Triple<String, String, List<GeneratedQuizQuestion>>> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, quizSchema, 6144)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, quizSchema, 6144)
            val prompt = content {
                images.take(4).forEach { image(ImageUtils.scaleDown(it, 960)) }
                text(
                    "Create a 5-question $difficulty difficulty quiz in $language mixing MCQ, OBJECTIVE, and SUBJECTIVE questions " +
                        "with clear explanations from: $sourceText"
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            val obj = JSONObject(jsonStr)
            val arr = obj.optJSONArray("questions") ?: JSONArray()
            val qs = (0 until arr.length()).map { i ->
                val q = arr.getJSONObject(i)
                val optsArr = q.optJSONArray("options") ?: JSONArray()
                val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
                GeneratedQuizQuestion(
                    type = q.optString("type", "MCQ"),
                    prompt = q.optString("prompt"),
                    options = opts,
                    correctAnswer = q.optString("correctAnswer"),
                    explanation = q.optString("explanation")
                )
            }
            Result.success(Triple(obj.optString("quizTitle", "Practice Quiz"), obj.optString("subject", "General"), qs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun scanSyllabus(
        sourceText: String,
        images: List<Bitmap>,
        language: String
    ): Result<Triple<String, String, List<GeneratedSyllabusChapter>>> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, syllabusSchema, 8192)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, syllabusSchema, 8192)
            val prompt = content {
                images.take(5).forEach { image(ImageUtils.scaleDown(it, 960)) }
                text(
                    "Scan these syllabus pages/text and extract structured chapters and topics with concise revision summaries " +
                        "and practice questions in $language. Input: $sourceText"
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            val obj = JSONObject(jsonStr)
            val chapArr = obj.optJSONArray("chapters") ?: JSONArray()
            val chapters = (0 until chapArr.length()).map { i ->
                val ch = chapArr.getJSONObject(i)
                val topArr = ch.optJSONArray("topics") ?: JSONArray()
                val topics = (0 until topArr.length()).map { j ->
                    val t = topArr.getJSONObject(j)
                    GeneratedSyllabusTopic(
                        title = t.optString("title"),
                        summary = t.optString("summary"),
                        practiceQuestion = t.optString("practiceQuestion")
                    )
                }
                GeneratedSyllabusChapter(
                    chapterTitle = ch.optString("chapterTitle", "Chapter ${i + 1}"),
                    topics = topics
                )
            }
            Result.success(Triple(obj.optString("syllabusTitle", "Scanned Syllabus"), obj.optString("subject", "General"), chapters))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Syllabus scan failed", e)
            Result.failure(e)
        }
    }

    suspend fun summarizeClassboard(boardText: String): Result<String> {
        return try {
            val primary = buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
            val fallback = buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
            val text = runWithFallback(primary, fallback) { model ->
                val acc = StringBuilder()
                model.generateContentStream(
                    "Summarize these whiteboard lesson notes cleanly into key formulas, concepts, and 3 quick takeaways:\n$boardText"
                ).collect { chunk ->
                    chunk.text?.let { acc.append(it) }
                }
                acc.toString()
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty classboard summary"))
            else Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateStudyTimerPlan(
        goalText: String,
        totalAvailableMinutes: Int,
        intensity: String,
        language: String
    ): Result<GeneratedStudyTimerPlan> {
        return try {
            val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, studyTimerSchema, 4096)
            val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, studyTimerSchema, 4096)
            val safeTotal = totalAvailableMinutes.coerceIn(15, 240)
            val prompt = content {
                text(
                    "Build a realistic, practical study timer schedule in $language for '$goalText'. " +
                        "Total available time: $safeTotal minutes. Intensity style: $intensity. " +
                        "Split into 2 to 5 focused study blocks whose focusMinutes and breakMinutes fit nicely within $safeTotal minutes. " +
                        "Keep each block's focusMinutes between 10 and 90, and breakMinutes between 3 and 20."
                )
            }
            val jsonStr = streamStructuredJson(primary, fallback, prompt)
            Result.success(parseStudyTimerJson(jsonStr, safeTotal))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Study timer generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun streamStructuredJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: Content
    ): String {
        val out = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(out.isNotBlank()) { "Model returned empty JSON response." }
        return out
    }

    companion object {
        fun parseStudyTimerJson(rawJson: String, fallbackTotalMinutes: Int): GeneratedStudyTimerPlan {
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("blocks") ?: JSONArray()
            val blocks = (0 until arr.length()).mapNotNull { idx ->
                val b = arr.optJSONObject(idx) ?: return@mapNotNull null
                val title = b.optString("title").trim().ifBlank { "Focus Block ${idx + 1}" }
                val technique = b.optString("technique").trim().ifBlank { "Pomodoro" }
                val focusMin = b.optInt("focusMinutes", 25).coerceIn(1, 180)
                val breakMin = b.optInt("breakMinutes", 5).coerceIn(0, 30)
                val goalNote = b.optString("goalNote").trim()
                GeneratedStudyBlock(
                    title = title,
                    technique = technique,
                    focusMinutes = focusMin,
                    breakMinutes = breakMin,
                    goalNote = goalNote
                )
            }
            require(blocks.isNotEmpty()) { "Generated study timer plan had no blocks." }
            val sumMinutes = blocks.sumOf { it.focusMinutes + it.breakMinutes }
            val total = obj.optInt("totalMinutes", sumMinutes).takeIf { it > 0 } ?: fallbackTotalMinutes
            return GeneratedStudyTimerPlan(
                planTitle = obj.optString("planTitle").trim().ifBlank { "Generated Study Timer Plan" },
                totalMinutes = total,
                blocks = blocks
            )
        }
    }
}
