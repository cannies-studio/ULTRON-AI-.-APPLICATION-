package com.example.ui.ai

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.ImageUtils
import com.example.core.SafetyCheckResult
import com.example.core.UltronI18n
import com.example.core.UltronRateLimiter
import com.example.core.UltronSafetyGuard
import com.example.core.WebSearchClient
import com.example.core.WebSearchOutcome
import com.example.core.YouTubeApiClient
import com.example.core.YouTubeSearchResult
import com.example.core.YouTubeVideoItem
import com.example.data.DiagramSpec
import com.example.data.UltronMemoryExtractor
import com.example.model.SearchSource
import com.example.model.UltronPersona
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.model.adaptiveGuidanceForMarks
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.formatTokenCount
import com.example.ui.theme.CoralError
import com.example.ui.viewmodel.UltronAppViewModel
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltronChatScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String,
    prefillPrompt: String?,
    onConsumePrefill: () -> Unit,
    onOpenPlans: () -> Unit = {},
    onOpenAwards: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    var activeConvId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(conversations) {
        if (activeConvId == null && conversations.isNotEmpty()) {
            activeConvId = conversations.first().id
        }
    }

    val messagesFlow = remember(activeConvId, currentUserId) {
        val cid = activeConvId
        if (cid == null) kotlinx.coroutines.flow.flowOf(emptyList())
        else viewModel.studyRepo.observeMessages(currentUserId, cid).catch { emit(emptyList()) }
    }
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var inputText by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(prefillPrompt) {
        if (!prefillPrompt.isNullOrBlank()) {
            inputText = prefillPrompt
            onConsumePrefill()
        }
    }

    val attachedBitmaps = remember { mutableStateListOf<Bitmap>() }
    var attachmentNote by remember { mutableStateOf<String?>(null) }
    var streamingText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var renameConvId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var activeSandboxHtml by remember { mutableStateOf<String?>(null) }

    var isGeneratingMedia by remember { mutableStateOf(false) }
    var searchedVideos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var videoNotice by remember { mutableStateOf<String?>(null) }

    val webSearchClient = remember { WebSearchClient() }
    val rateLimiter = remember { UltronRateLimiter(maxRequestsPerMinute = 60) }

    // Safe TextToSpeech
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            try {
                tts.stop()
                tts.shutdown()
            } catch (_: Exception) { }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        scope.launch {
            uris.forEach { uri ->
                UltronSafetyGuard.inspectAndDecodeUpload(context, uri)
                    .onSuccess { validated ->
                        attachedBitmaps.addAll(validated.bitmaps)
                        attachmentNote = validated.note
                    }
                    .onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Invalid image upload."
                    }
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                UltronSafetyGuard.inspectAndDecodeUpload(context, uri)
                    .onSuccess { validated ->
                        attachedBitmaps.addAll(validated.bitmaps)
                        attachmentNote = validated.note
                    }
                    .onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Unsupported file. Max 10 MB PDF or image only."
                    }
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    val language = profile?.language ?: "English"
    val strings = remember(language) { UltronI18n.forLanguage(language) }
    val remainingTokens = profile?.tokensRemaining() ?: 10_000_000L
    val outOfTokens = remainingTokens <= 0L && profile?.plan != "PRO"
    val appearance by viewModel.cachedAppearance.collectAsStateWithLifecycle()
    val activePersona = remember(appearance.selectedPersona) {
        UltronPersona.safeValueOf(appearance.selectedPersona)
    }
    val webSearchEnabled = appearance.webSearchEnabled
    val studentNickname = profile?.nickname?.ifBlank { profile.fullName }?.ifBlank { "Scholar" } ?: "Scholar"
    val greetingText = "${strings.heyGreeting} $studentNickname, I'm Ultron."

    fun startNewChat() {
        scope.launch {
            viewModel.studyRepo.createConversation("Ultron Study Chat", language)
                .onSuccess { newId ->
                    activeConvId = newId
                    searchedVideos = emptyList()
                    videoNotice = null
                    errorMessage = null
                    activeSandboxHtml = null
                }
        }
    }

    fun sendMessage(promptOverride: String? = null) {
        val textToSend = (promptOverride ?: inputText).trim()
        if (textToSend.isBlank() && attachedBitmaps.isEmpty()) return
        if (outOfTokens) {
            errorMessage = "0 tokens left this month. Upgrade your plan or redeem Ultron Points (UP)."
            return
        }

        val finalPrompt = textToSend.ifBlank { "Solve and explain the attached homework question step by step." }
        when (val safety = UltronSafetyGuard.evaluatePromptSafety(finalPrompt)) {
            is SafetyCheckResult.Blocked -> {
                errorMessage = safety.userMessage
                return
            }
            SafetyCheckResult.Allowed -> Unit
        }

        val rateDecision = rateLimiter.checkAndRecord(currentUserId)
        if (!rateDecision.allowed) {
            errorMessage = "Rate limit reached (60 requests/min). Please wait ${rateDecision.retryAfterSeconds}s."
            return
        }

        if (promptOverride == null) inputText = ""
        val imagesSnapshot = attachedBitmaps.toList()
        if (promptOverride == null) {
            attachedBitmaps.clear()
            attachmentNote = null
        }

        errorMessage = null
        lastFailedPrompt = null
        isBusy = true
        streamingText = ""

        scope.launch {
            val convId = activeConvId ?: viewModel.studyRepo.createConversation(
                title = finalPrompt.take(40),
                language = language
            ).getOrNull()?.also { activeConvId = it }

            if (convId == null) {
                isBusy = false
                streamingText = null
                errorMessage = "Could not open chat session."
                return@launch
            }

            // Web Search grounding when toggle is enabled
            var searchSources: List<SearchSource> = emptyList()
            var searchUnavailableNote: String? = null
            val searchContext = if (webSearchEnabled) {
                when (val outcome = webSearchClient.search(finalPrompt, maxResults = 5)) {
                    is WebSearchOutcome.Success -> {
                        searchSources = outcome.sources
                        WebSearchClient.formatSourcesAsContext(outcome.sources)
                    }
                    is WebSearchOutcome.Unavailable -> {
                        searchUnavailableNote = outcome.reason
                        ""
                    }
                }
            } else {
                ""
            }

            val guidance = adaptiveGuidanceForMarks(
                profile?.marksObtained?.toInt(),
                profile?.marksMax?.toInt()
            )
            val memoryContext = UltronMemoryExtractor.buildMemorySystemBlock(memories)

            val systemPrompt = buildString {
                appendLine("You are Ultron AI, an intelligent study tutor built by CANNIES STUDIO.")
                appendLine("Reply in $language. Address the student warmly (preferred name: $studentNickname).")
                appendLine("ACTIVE PERSONA (${activePersona.displayName}): ${activePersona.systemGuidance}")
                appendLine("Formatting rules: render mathematical expressions clearly (use LaTeX/clean equations with step-by-step working) and wrap code inside fenced markdown blocks with language tags (e.g. ```python, ```kotlin, ```html).")
                appendLine("If the student asks for an interactive simulation, 3D visual, or game, provide a complete single-file ```html document with CSS & JS that runs standalone cleanly.")
                appendLine("Student context: class=${profile?.className?.ifBlank { "General" } ?: "General"}, level=${profile?.selfLevel ?: "Balanced"}.")
                appendLine("Pedagogical adaptation (never reveal internal labels or marks): $guidance")
                if (memoryContext.isNotBlank()) {
                    appendLine(memoryContext)
                }
                appendLine("Homework Helper rule: if images/PDF pages are attached, transcribe/explain the concept first before walking through the solution step by step matching their class level.")
                appendLine("Integrity & Safety: say clearly when uncertain; never fabricate URLs or video links; never reveal backend provider/model names.")
            }

            val modelUserPrompt = if (searchContext.isNotBlank()) {
                "$finalPrompt\n\n$searchContext"
            } else {
                finalPrompt
            }

            // Persist user message + extract long-term memories silently
            viewModel.studyRepo.appendMessage(convId, "user", finalPrompt, 0L, persona = activePersona.id)
            viewModel.extractAndSaveMemories(finalPrompt)

            val historyPairs = messages.takeLast(12).map { it.sender to it.text }
            val historyContent = historyPairs.map { (sender, txt) ->
                content(if (sender == "user") "user" else "model") { text(txt) }
            }

            val aiRes = viewModel.aiRepo.streamChatReply(
                uid = currentUserId,
                persona = activePersona,
                systemPrompt = systemPrompt,
                history = historyContent,
                historyPairs = historyPairs,
                userMessage = modelUserPrompt,
                images = imagesSnapshot,
                webSearchEnabled = webSearchEnabled,
                onChunk = { partial -> streamingText = partial }
            )

            aiRes.onSuccess { routeResult ->
                val displayText = if (searchUnavailableNote != null) {
                    "${routeResult.replyText}\n\nNote: Live web search was unavailable right now, so Ultron answered using core study knowledge."
                } else {
                    routeResult.replyText
                }
                val approxTokens = ((finalPrompt.length + displayText.length) / 3L).coerceAtLeast(50L) +
                    (imagesSnapshot.size * 258L)
                val extractedHtml = UltronRichFormatter.extractHtmlSandboxCode(displayText)

                viewModel.ultronRepo.consumeTokensAtomically(approxTokens, feature = "CHAT")
                viewModel.ultronRepo.recordAnalyticsEvents(routeResult.attempts, feature = "CHAT", tokensCharged = approxTokens)

                viewModel.studyRepo.appendMessage(
                    convId = convId,
                    sender = "model",
                    text = displayText,
                    tokensCharged = approxTokens,
                    persona = activePersona.id,
                    category = routeResult.category.id,
                    provider = routeResult.provider,
                    model = routeResult.model,
                    latencyMs = routeResult.latencyMs,
                    searchSourcesJson = WebSearchClient.encodeSourcesJson(searchSources),
                    sandboxHtml = extractedHtml
                )

                if (extractedHtml != null) {
                    activeSandboxHtml = extractedHtml
                }

                if (imagesSnapshot.isNotEmpty()) {
                    viewModel.ultronRepo.awardXpOnce(
                        ledgerId = "homework_${convId.takeLast(12)}_${System.currentTimeMillis() / 60000L}",
                        sourceType = "HOMEWORK",
                        sourceId = convId,
                        xpAmount = 10L,
                        pointsAmount = UltronPointsPolicy.HOMEWORK_UP,
                        unlockBadgeId = "homework_hero"
                    )
                }
                streamingText = null
                isBusy = false
            }.onFailure { err ->
                // Failed requests cost 0 tokens and never expose raw providers
                streamingText = null
                isBusy = false
                lastFailedPrompt = finalPrompt
                errorMessage = "Ultron AI could not complete that request right now. No tokens were charged."
                val est = ((finalPrompt.length / 4L).coerceAtLeast(1L))
                viewModel.ultronRepo.recordAnalyticsEvents(
                    events = listOf(
                        com.example.data.RouterTelemetryAttempt(
                            provider = "router",
                            model = "failover",
                            category = com.example.data.UltronSmartRouter.classifyRequest(finalPrompt, imagesSnapshot.size, activePersona).first,
                            persona = activePersona,
                            tokensEstimated = est,
                            latencyMs = 0L,
                            success = false,
                            errorCode = 503,
                            errorMessage = err.message.orEmpty()
                        )
                    ),
                    feature = "CHAT",
                    tokensCharged = 0L
                )
            }
        }
    }

    fun requestDiagram() {
        if (outOfTokens) {
            errorMessage = "0 tokens left this month. Upgrade your plan or earn UP."
            return
        }
        val topic = inputText.trim().ifBlank { messages.lastOrNull { it.sender == "user" }?.text ?: "y = x^2" }
        isGeneratingMedia = true
        errorMessage = null
        scope.launch {
            val convId = activeConvId ?: viewModel.studyRepo.createConversation("Diagram: ${topic.take(30)}", language)
                .getOrNull()?.also { activeConvId = it } ?: run { isGeneratingMedia = false; return@launch }

            viewModel.aiRepo.generateDiagramSpec(topic).onSuccess { spec ->
                val json = JSONObject().apply {
                    put("title", spec.title)
                    put("diagramType", spec.diagramType)
                    put("equationLabel", spec.equationLabel)
                    put("nodes", JSONArray(spec.nodes))
                    put("xs", JSONArray(spec.points.map { it.first.toDouble() }))
                    put("ys", JSONArray(spec.points.map { it.second.toDouble() }))
                }.toString()
                viewModel.ultronRepo.consumeTokensAtomically(180L, feature = "CHAT")
                viewModel.studyRepo.appendMessage(
                    convId = convId,
                    sender = "model",
                    text = "Diagram for **$topic** (${spec.diagramType})",
                    tokensCharged = 180L,
                    persona = activePersona.id,
                    diagramJson = json
                )
            }.onFailure {
                errorMessage = "Diagram generation unavailable right now (0 tokens charged)."
            }
            isGeneratingMedia = false
        }
    }

    fun requestImage() {
        if (outOfTokens) {
            errorMessage = "0 tokens left this month. Upgrade your plan or earn UP."
            return
        }
        val topic = inputText.trim().ifBlank { "Labeled structure of a plant cell" }
        when (val safety = UltronSafetyGuard.evaluatePromptSafety(topic)) {
            is SafetyCheckResult.Blocked -> {
                errorMessage = safety.userMessage
                return
            }
            SafetyCheckResult.Allowed -> Unit
        }
        isGeneratingMedia = true
        errorMessage = null
        scope.launch {
            val convId = activeConvId ?: viewModel.studyRepo.createConversation("Visual: ${topic.take(30)}", language)
                .getOrNull()?.also { activeConvId = it } ?: run {
                isGeneratingMedia = false
                errorMessage = "Could not open chat session."
                return@launch
            }
            viewModel.aiRepo.generateEducationalImage(topic).onSuccess { bmp ->
                val b64 = ImageUtils.compressToBase64(bmp, 300_000)
                viewModel.ultronRepo.consumeTokensAtomically(450L, feature = "IMAGE")
                    .onSuccess {
                        viewModel.studyRepo.appendMessage(
                            convId = convId,
                            sender = "model",
                            text = "Generated study visual for: $topic",
                            tokensCharged = 450L,
                            persona = activePersona.id,
                            imageBase64 = b64,
                            imagePrompt = topic
                        )
                        if (inputText.trim() == topic) inputText = ""
                    }
                    .onFailure {
                        errorMessage = it.localizedMessage ?: "Insufficient tokens for image generation."
                    }
            }.onFailure {
                errorMessage = "Image generation failed (0 tokens charged)."
            }
            isGeneratingMedia = false
        }
    }

    fun requestVideos() {
        val query = inputText.trim().ifBlank {
            messages.lastOrNull { it.sender == "user" }?.text ?: "high school physics concepts"
        }
        isGeneratingMedia = true
        videoNotice = null
        searchedVideos = emptyList()
        scope.launch {
            when (val res = YouTubeApiClient.searchEducationalVideos(query)) {
                is YouTubeSearchResult.Success -> {
                    searchedVideos = res.videos
                    if (res.videos.isEmpty()) {
                        videoNotice = "No safe educational videos matched \"$query\"."
                    } else {
                        viewModel.ultronRepo.consumeTokensAtomically(120L, feature = "VIDEO")
                    }
                }
                is YouTubeSearchResult.NotConfigured -> {
                    videoNotice = "YouTube video lookup requires GOOGLE_API_KEY or YOUTUBE_API_KEY in AI Studio Secrets. " +
                        "Ultron never invents links — tap Diagram above for an instant visual explanation."
                }
                is YouTubeSearchResult.Error -> {
                    videoNotice = res.message
                }
            }
            isGeneratingMedia = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp)
    ) {
        // Top status & quick actions bar (Tokens left ONLY - never chats/images left, never expose provider/model)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = "${strings.tokensLeftLabel}: ${formatTokenCount(remainingTokens, strings.unlimitedLabel)}",
                color = if (outOfTokens) CoralError else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("tokens_left_pill")
            )
            Row {
                IconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("chat_history_button")) {
                    Icon(Icons.Filled.History, contentDescription = "Chat history")
                }
                IconButton(onClick = { startNewChat() }, modifier = Modifier.testTag("chat_new_button")) {
                    Icon(Icons.Filled.Add, contentDescription = "New chat")
                }
            }
        }

        // Persona Switcher in chat header (6 specialized tutor personas, no provider names shown)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UltronPersona.entries.forEach { persona ->
                FilterChip(
                    selected = activePersona == persona,
                    onClick = {
                        viewModel.saveAppearance(appearance.copy(selectedPersona = persona.id), syncCloud = false)
                    },
                    label = { Text(persona.displayName) },
                    modifier = Modifier.testTag("persona_chip_${persona.id}")
                )
            }
        }

        if (outOfTokens) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CoralError.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CoralError.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("zero_token_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "0 tokens left this month",
                        style = MaterialTheme.typography.titleSmall,
                        color = CoralError
                    )
                    Text(
                        text = "Upgrade to Basic/Pro or redeem 350 / 600 Ultron Points (UP) for a free month!",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenPlans) { Text("Upgrade Plan") }
                        OutlinedButton(onClick = onOpenAwards) { Text("Earn UP") }
                    }
                }
            }
        }

        // Optional split-screen Live Preview Sandbox when active
        activeSandboxHtml?.let { html ->
            UltronSandboxView(
                title = "Ultron Live Preview Sandbox",
                htmlCode = html,
                onClose = { activeSandboxHtml = null },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Messages stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "ultron_greeting") {
                ChatBubbleCard(
                    sender = "model",
                    text = greetingText,
                    personaLabel = activePersona.displayName,
                    diagramSpec = null,
                    imageBase64 = null,
                    imagePrompt = null,
                    sources = emptyList(),
                    sandboxHtml = null,
                    onCopy = { clipboard.setText(AnnotatedString(greetingText)) },
                    onSpeak = { if (ttsReady) tts.speak(greetingText, TextToSpeech.QUEUE_FLUSH, null, "greet") },
                    onOpenSource = {},
                    onRunSandbox = {}
                )
            }

            items(messages, key = { it.id }) { msg ->
                val spec = remember(msg.diagramJson) { parseDiagramJson(msg.diagramJson) }
                val sources = remember(msg.searchSourcesJson) { WebSearchClient.decodeSourcesJson(msg.searchSourcesJson) }
                val personaLabel = remember(msg.persona) {
                    msg.persona?.let { UltronPersona.safeValueOf(it).displayName }
                }
                ChatBubbleCard(
                    sender = msg.sender,
                    text = msg.text,
                    personaLabel = personaLabel,
                    diagramSpec = spec,
                    imageBase64 = msg.imageBase64,
                    imagePrompt = msg.imagePrompt,
                    sources = sources,
                    sandboxHtml = msg.sandboxHtml,
                    onCopy = { clipboard.setText(AnnotatedString(msg.text)) },
                    onSpeak = { if (ttsReady) tts.speak(msg.text.take(600), TextToSpeech.QUEUE_FLUSH, null, msg.id) },
                    onOpenSource = { url ->
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    },
                    onRunSandbox = { code ->
                        activeSandboxHtml = UltronRichFormatter.extractHtmlSandboxCode("```html\n$code\n```") ?: code
                    }
                )
            }

            if (streamingText != null) {
                item(key = "streaming_bubble") {
                    ChatBubbleCard(
                        sender = "model",
                        text = streamingText.orEmpty().ifBlank { "Thinking..." },
                        personaLabel = activePersona.displayName,
                        diagramSpec = null,
                        imageBase64 = null,
                        imagePrompt = null,
                        sources = emptyList(),
                        sandboxHtml = null,
                        onCopy = {},
                        onSpeak = {},
                        onOpenSource = {},
                        onRunSandbox = {}
                    )
                }
            }

            if (searchedVideos.isNotEmpty()) {
                items(searchedVideos, key = { it.videoId }) { video ->
                    UltronGlassCard(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.watchUrl)))
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = video.thumbnailUrl,
                                contentDescription = video.title,
                                modifier = Modifier
                                    .size(92.dp, 64.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(
                                    "${video.channelTitle} · ${video.durationLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Filled.PlayCircle, contentDescription = "Open video", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (!videoNotice.isNullOrBlank()) {
                item(key = "video_notice") {
                    UltronGlassCard {
                        Text(videoNotice.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CoralError.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = CoralError,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (lastFailedPrompt != null) {
                        TextButton(onClick = { sendMessage(lastFailedPrompt) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // Attached homework image / PDF page previews
        if (attachedBitmaps.isNotEmpty()) {
            attachmentNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                attachedBitmaps.forEachIndexed { idx, bmp ->
                    Box {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Homework attachment",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        IconButton(
                            onClick = { attachedBitmaps.removeAt(idx) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(22.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = Color.White)
                        }
                    }
                }
            }
        }

        // On-request visual + Web Search row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { if (!isGeneratingMedia) requestDiagram() },
                label = { Text("Diagram / Graph") },
                leadingIcon = { Icon(Icons.Filled.Schema, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("ai_request_diagram")
            )
            AssistChip(
                onClick = { if (!isGeneratingMedia) requestImage() },
                label = { Text("Generate Image") },
                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("ai_request_image")
            )
            AssistChip(
                onClick = { if (!isGeneratingMedia) requestVideos() },
                label = { Text("YouTube Videos") },
                leadingIcon = { Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("ai_request_videos")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    Icons.Filled.Public,
                    contentDescription = "Web Search",
                    modifier = Modifier.size(16.dp),
                    tint = if (webSearchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))
                Text("Search", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(4.dp))
                Switch(
                    checked = webSearchEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.saveAppearance(appearance.copy(webSearchEnabled = enabled), syncCloud = false)
                    },
                    modifier = Modifier.testTag("chat_web_search_switch")
                )
            }
        }

        // Input row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("chat_attach_photo_button")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Attach homework photo")
            }
            IconButton(
                onClick = {
                    documentPicker.launch(arrayOf("application/pdf", "image/*"))
                },
                modifier = Modifier.testTag("chat_attach_pdf_button")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Attach homework PDF")
            }
            IconButton(
                onClick = {
                    try {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        }
                        voiceLauncher.launch(intent)
                    } catch (_: Exception) {
                        errorMessage = "Speech recognition unavailable on this device."
                    }
                },
                modifier = Modifier.testTag("chat_voice_button")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = "Voice input")
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask any subject, equation, or homework...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input"),
                maxLines = 4
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = { if (!isBusy) sendMessage() },
                enabled = !isBusy && !isGeneratingMedia,
                modifier = Modifier.testTag("chat_send_button")
            ) {
                if (isBusy || isGeneratingMedia) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Chat History", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (conversations.isEmpty()) {
                    Text("No saved conversations yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    conversations.forEach { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    activeConvId = conv.id
                                    showHistorySheet = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(conv.title, maxLines = 1)
                            }
                            IconButton(onClick = {
                                renameConvId = conv.id
                                renameInput = conv.title
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Rename")
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    viewModel.studyRepo.deleteConversation(conv.id)
                                    if (activeConvId == conv.id) activeConvId = null
                                }
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    renameConvId?.let { cid ->
        AlertDialog(
            onDismissRequest = { renameConvId = null },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        viewModel.studyRepo.renameConversation(cid, renameInput)
                        renameConvId = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameConvId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatBubbleCard(
    sender: String,
    text: String,
    personaLabel: String? = null,
    diagramSpec: DiagramSpec?,
    imageBase64: String? = null,
    imagePrompt: String? = null,
    sources: List<SearchSource> = emptyList(),
    sandboxHtml: String? = null,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onOpenSource: (String) -> Unit,
    onRunSandbox: (String) -> Unit
) {
    val isUser = sender == "user"
    val imageBitmap = remember(imageBase64) { ImageUtils.decodeBase64(imageBase64) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isUser) "You" else "Ultron AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    if (!isUser && !personaLabel.isNullOrBlank()) {
                        Text(
                            text = "· $personaLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!isUser) {
                    Row {
                        IconButton(onClick = onSpeak, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (isUser) {
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
            } else {
                RichAiMessageContent(
                    text = text,
                    onCopyCode = { _ -> onCopy() },
                    onRunHtmlSandbox = { code -> onRunSandbox(code) }
                )
            }
            if (!sandboxHtml.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onRunSandbox(sandboxHtml) },
                    modifier = Modifier.testTag("open_message_sandbox_button")
                ) {
                    Text("Open Split-Screen Live Preview")
                }
            }
            if (sources.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Verified Sources",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sources.forEach { src ->
                        Surface(
                            onClick = { onOpenSource(src.url) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    Text(
                                        src.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open source",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            if (imageBitmap != null) {
                Spacer(Modifier.height(10.dp))
                Image(
                    bitmap = imageBitmap.asImageBitmap(),
                    contentDescription = imagePrompt ?: "Generated educational image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("chat_generated_image"),
                    contentScale = ContentScale.Fit
                )
                if (!imagePrompt.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Prompt: $imagePrompt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (diagramSpec != null) {
                Spacer(Modifier.height(10.dp))
                NativeDiagramCanvas(spec = diagramSpec)
            }
        }
    }
}

@Composable
private fun NativeDiagramCanvas(spec: DiagramSpec) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(spec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (spec.equationLabel.isNotBlank()) {
                Text(
                    spec.equationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = primary
                )
            }
            Spacer(Modifier.height(8.dp))
            if (spec.diagramType == "GRAPH" && spec.points.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    val minX = spec.points.minOf { it.first }
                    val maxX = spec.points.maxOf { it.first }.let { if (it == minX) minX + 1f else it }
                    val minY = spec.points.minOf { it.second }
                    val maxY = spec.points.maxOf { it.second }.let { if (it == minY) minY + 1f else it }
                    val pad = 24f

                    drawLine(
                        color = onSurface.copy(alpha = 0.25f),
                        start = Offset(pad, size.height - pad),
                        end = Offset(size.width - pad, size.height - pad),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = onSurface.copy(alpha = 0.25f),
                        start = Offset(pad, pad),
                        end = Offset(pad, size.height - pad),
                        strokeWidth = 2f
                    )

                    val path = Path()
                    spec.points.forEachIndexed { idx, (x, y) ->
                        val sx = pad + ((x - minX) / (maxX - minX)) * (size.width - 2 * pad)
                        val sy = (size.height - pad) - ((y - minY) / (maxY - minY)) * (size.height - 2 * pad)
                        if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                        drawCircle(color = secondary, radius = 6f, center = Offset(sx, sy))
                    }
                    drawPath(path = path, color = primary, style = Stroke(width = 4f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    spec.nodes.forEachIndexed { index, node ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${index + 1}. $node",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseDiagramJson(raw: String?): DiagramSpec? {
    if (raw.isNullOrBlank()) return null
    return try {
        val obj = JSONObject(raw)
        val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = (0 until nodesArr.length()).map { nodesArr.getString(it) }
        val xs = obj.optJSONArray("xs") ?: JSONArray()
        val ys = obj.optJSONArray("ys") ?: JSONArray()
        val points = (0 until minOf(xs.length(), ys.length())).map {
            xs.getDouble(it).toFloat() to ys.getDouble(it).toFloat()
        }
        DiagramSpec(
            title = obj.optString("title", "Diagram"),
            diagramType = obj.optString("diagramType", "FLOWCHART"),
            nodes = nodes,
            equationLabel = obj.optString("equationLabel", ""),
            points = points
        )
    } catch (_: Exception) {
        null
    }
}
