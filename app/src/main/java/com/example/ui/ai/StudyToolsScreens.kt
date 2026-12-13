package com.example.ui.ai

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ImageUtils
import com.example.data.GeneratedFlashcard
import com.example.data.GeneratedQuizQuestion
import com.example.data.GeneratedSyllabusChapter
import com.example.data.GeneratedSyllabusTopic
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun FlashcardsScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val decks by viewModel.flashcards.collectAsStateWithLifecycle()

    var sourceText by remember { mutableStateOf("") }
    val images = remember { mutableStateListOf<Bitmap>() }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var activeDeckId by remember { mutableStateOf<String?>(null) }
    var cardIndex by remember { mutableIntStateOf(0) }
    var showBack by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        uris.forEach { uri -> ImageUtils.decodeSampledBitmap(context, uri, 960)?.let { images.add(it) } }
    }

    val activeDeck = decks.firstOrNull { it.id == activeDeckId }
    val activeCards = remember(activeDeck?.cardsJson) { parseFlashcards(activeDeck?.cardsJson) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeDeck != null && activeCards.isNotEmpty()) {
            val safeIdx = cardIndex.coerceIn(0, activeCards.lastIndex)
            val card = activeCards[safeIdx]
            item(key = "active_card") {
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${activeDeck.title} (${safeIdx + 1}/${activeCards.size})", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { activeDeckId = null }) { Text("All Decks") }
                    }
                    Spacer(Modifier.height(12.dp))
                    UltronGlassCard(onClick = { showBack = !showBack }) {
                        Text(
                            if (showBack) "ANSWER" else "QUESTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (showBack) card.back else card.front,
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (!showBack && card.hint.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Hint: ${card.hint}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tap card to flip", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val updated = activeCards.toMutableList()
                                updated[safeIdx] = card.copy(known = false, box = 1)
                                scope.launch {
                                    viewModel.studyRepo.saveFlashcardDeck(
                                        activeDeck.id, activeDeck.title, activeDeck.subject,
                                        encodeFlashcards(updated), updated.size.toLong(),
                                        updated.count { it.known }.toLong(), activeDeck.xpAwarded
                                    )
                                }
                                showBack = false
                                cardIndex = (safeIdx + 1) % activeCards.size
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Needs Review")
                        }
                        Button(
                            onClick = {
                                val updated = activeCards.toMutableList()
                                updated[safeIdx] = card.copy(known = true, box = card.box + 1)
                                val mastered = updated.count { it.known }.toLong()
                                val shouldAward = !activeDeck.xpAwarded && mastered >= updated.size
                                scope.launch {
                                    viewModel.studyRepo.saveFlashcardDeck(
                                        activeDeck.id, activeDeck.title, activeDeck.subject,
                                        encodeFlashcards(updated), updated.size.toLong(),
                                        mastered, activeDeck.xpAwarded || shouldAward
                                    )
                                    if (shouldAward) {
                                        viewModel.ultronRepo.awardXpOnce(
                                            "flashcard_${activeDeck.id}", "FLASHCARD_DECK", activeDeck.id,
                                            15L, UltronPointsPolicy.FLASHCARD_UP, "flashcard_pro"
                                        ).onSuccess { awarded ->
                                            if (awarded) viewModel.showBanner("Deck mastered! +${UltronPointsPolicy.FLASHCARD_UP} UP")
                                        }
                                    }
                                }
                                showBack = false
                                cardIndex = (safeIdx + 1) % activeCards.size
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Known")
                        }
                    }
                }
            }
        }

        item(key = "create_deck") {
            UltronGlassCard {
                Text("Create Flashcards from Notes or Photos", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Topic, chapter notes, or paste text") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flashcards_input"),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Photos (${images.size})")
                    }
                    Button(
                        onClick = {
                            if (sourceText.isBlank() && images.isEmpty()) {
                                errorMsg = "Enter text or attach photos."
                                return@Button
                            }
                            isGenerating = true
                            errorMsg = null
                            scope.launch {
                                viewModel.aiRepo.generateFlashcards(sourceText, images.toList(), profile?.language ?: "English")
                                    .onSuccess { (title, subject, cards) ->
                                        viewModel.studyRepo.saveFlashcardDeck(
                                            null, title, subject, encodeFlashcards(cards),
                                            cards.size.toLong(), 0L, false
                                        )
                                        viewModel.ultronRepo.consumeTokensAtomically(240L, feature = "FLASHCARD")
                                        sourceText = ""
                                        images.clear()
                                    }
                                    .onFailure { errorMsg = it.localizedMessage ?: "Generation failed." }
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating,
                        modifier = Modifier.testTag("generate_flashcards_button")
                    ) {
                        if (isGenerating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Generate Deck")
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMsg.orEmpty(), color = CoralError, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        items(decks, key = { it.id }) { deck ->
            UltronGlassCard(onClick = {
                activeDeckId = deck.id
                cardIndex = 0
                showBack = false
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(deck.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${deck.subject} · ${deck.masteredCount}/${deck.cardCount} mastered",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { scope.launch { viewModel.studyRepo.deleteFlashcardDeck(deck.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete deck")
                    }
                }
            }
        }
    }
}

@Composable
fun QuizScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()

    var sourceText by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("MEDIUM") }
    val images = remember { mutableStateListOf<Bitmap>() }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var activeQuizId by remember { mutableStateOf<String?>(null) }
    val userAnswers = remember { mutableMapOf<Int, String>() }
    var graded by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        uris.forEach { uri -> ImageUtils.decodeSampledBitmap(context, uri, 960)?.let { images.add(it) } }
    }

    val activeQuiz = quizzes.firstOrNull { it.id == activeQuizId }
    val questions = remember(activeQuiz?.questionsJson) { parseQuizQuestions(activeQuiz?.questionsJson) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeQuiz != null && questions.isNotEmpty()) {
            item(key = "active_quiz_header") {
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${activeQuiz.title} (${activeQuiz.difficulty})", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { activeQuizId = null }) { Text("Back") }
                    }
                    if (activeQuiz.completed || graded) {
                        Text(
                            "Score: ${activeQuiz.score} / ${questions.size}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Emerald
                        )
                    }
                }
            }

            items(questions.indices.toList(), key = { "q_$it" }) { idx ->
                val q = questions[idx]
                var answerText by remember(activeQuiz.id, idx) { mutableStateOf(userAnswers[idx].orEmpty()) }
                UltronGlassCard {
                    StatusPill(label = q.type, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text("${idx + 1}. ${q.prompt}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (q.options.isNotEmpty()) {
                        q.options.forEach { opt ->
                            val picked = answerText == opt
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    if (!graded && !activeQuiz.completed) {
                                        answerText = opt
                                        userAnswers[idx] = opt
                                    }
                                },
                                label = { Text(opt) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = answerText,
                            onValueChange = {
                                answerText = it
                                userAnswers[idx] = it
                            },
                            label = { Text("Your Answer") },
                            enabled = !graded && !activeQuiz.completed,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (graded || activeQuiz.completed) {
                        Spacer(Modifier.height(8.dp))
                        Text("Answer: ${q.correctAnswer}", color = Emerald, fontWeight = FontWeight.SemiBold)
                        Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (!graded && !activeQuiz.completed) {
                item(key = "submit_quiz") {
                    Button(
                        onClick = {
                            val correctCount = questions.indices.count { i ->
                                val expected = questions[i].correctAnswer.trim().lowercase()
                                val given = userAnswers[i].orEmpty().trim().lowercase()
                                given.isNotBlank() && (given == expected || expected.contains(given))
                            }.toLong()
                            graded = true
                            scope.launch {
                                viewModel.studyRepo.saveQuiz(
                                    activeQuiz.id, activeQuiz.title, activeQuiz.subject,
                                    activeQuiz.difficulty, activeQuiz.questionsJson,
                                    correctCount, questions.size.toLong(), true, true
                                )
                                if (!activeQuiz.xpAwarded) {
                                    val badge = if (correctCount >= questions.size) "perfect_score" else "quiz_starter"
                                    viewModel.ultronRepo.awardXpOnce(
                                        "quiz_${activeQuiz.id}", "QUIZ", activeQuiz.id,
                                        15L, UltronPointsPolicy.QUIZ_UP, badge
                                    ).onSuccess { awarded ->
                                        if (awarded) viewModel.showBanner("Quiz graded! +${UltronPointsPolicy.QUIZ_UP} UP")
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Submit Quiz (+${UltronPointsPolicy.QUIZ_UP} UP)")
                    }
                }
            }
        }

        item(key = "new_quiz_card") {
            UltronGlassCard {
                Text("Generate Ultron Quiz", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Syllabus topic or paste notes") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("EASY", "MEDIUM", "HARD").forEach { level ->
                        FilterChip(
                            selected = difficulty == level,
                            onClick = { difficulty = level },
                            label = { Text(level) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text("Photos (${images.size})")
                    }
                    Button(
                        onClick = {
                            if (sourceText.isBlank() && images.isEmpty()) {
                                errorMsg = "Enter a topic or attach notes."
                                return@Button
                            }
                            isGenerating = true
                            errorMsg = null
                            scope.launch {
                                viewModel.aiRepo.generateQuiz(sourceText, difficulty, images.toList(), profile?.language ?: "English")
                                    .onSuccess { (title, subject, qs) ->
                                        viewModel.studyRepo.saveQuiz(
                                            null, title, subject, difficulty,
                                            encodeQuizQuestions(qs), 0L, qs.size.toLong(), false, false
                                        ).onSuccess { qid ->
                                            activeQuizId = qid
                                            userAnswers.clear()
                                            graded = false
                                        }
                                        viewModel.ultronRepo.consumeTokensAtomically(280L, feature = "QUIZ")
                                        sourceText = ""
                                        images.clear()
                                    }
                                    .onFailure { errorMsg = it.localizedMessage ?: "Quiz generation failed." }
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating
                    ) {
                        if (isGenerating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Create Quiz")
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg.orEmpty(), color = CoralError, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        items(quizzes, key = { it.id }) { q ->
            UltronGlassCard(onClick = {
                activeQuizId = q.id
                userAnswers.clear()
                graded = q.completed
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(q.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${q.subject} · ${q.difficulty} · ${if (q.completed) "Score ${q.score}/${q.totalQuestions}" else "In Progress"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { scope.launch { viewModel.studyRepo.deleteQuiz(q.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete quiz")
                    }
                }
            }
        }
    }
}

@Composable
fun SyllabusScannerScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syllabi by viewModel.syllabi.collectAsStateWithLifecycle()

    var sourceText by remember { mutableStateOf("") }
    val images = remember { mutableStateListOf<Bitmap>() }
    var isScanning by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        uris.forEach { uri -> ImageUtils.decodeSampledBitmap(context, uri, 960)?.let { images.add(it) } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "scan_card") {
            UltronGlassCard {
                Text("Syllabus Scanner", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Paste syllabus outline or attach textbook pages") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text("Pages (${images.size})")
                    }
                    Button(
                        onClick = {
                            if (sourceText.isBlank() && images.isEmpty()) {
                                errorMsg = "Add syllabus text or photos."
                                return@Button
                            }
                            isScanning = true
                            errorMsg = null
                            scope.launch {
                                viewModel.aiRepo.scanSyllabus(sourceText, images.toList(), profile?.language ?: "English")
                                    .onSuccess { (title, subject, chapters) ->
                                        val total = chapters.sumOf { it.topics.size }.toLong()
                                        viewModel.studyRepo.saveSyllabus(
                                            null, title, subject, encodeChapters(chapters), 0L, total
                                        )
                                        viewModel.ultronRepo.consumeTokensAtomically(340L, feature = "SYLLABUS")
                                        viewModel.ultronRepo.awardXpOnce(
                                            "syllabus_${System.currentTimeMillis() / 86400000L}",
                                            "SYLLABUS", title, 15L, UltronPointsPolicy.SYLLABUS_UP, "syllabus_explorer"
                                        )
                                        sourceText = ""
                                        images.clear()
                                    }
                                    .onFailure { errorMsg = it.localizedMessage ?: "Scan failed." }
                                isScanning = false
                            }
                        },
                        enabled = !isScanning
                    ) {
                        if (isScanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Extract Study Plan")
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg.orEmpty(), color = CoralError, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        items(syllabi, key = { it.id }) { plan ->
            val chapters = remember(plan.chaptersJson) { parseChapters(plan.chaptersJson) }
            UltronGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plan.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${plan.subject} · ${plan.completedTopics}/${plan.totalTopics} topics completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { scope.launch { viewModel.studyRepo.deleteSyllabus(plan.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete syllabus")
                    }
                }
                Spacer(Modifier.height(8.dp))
                chapters.forEachIndexed { chIdx, ch ->
                    Text(ch.chapterTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    ch.topics.forEachIndexed { tIdx, topic ->
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                            Checkbox(
                                checked = topic.completed,
                                onCheckedChange = { checked ->
                                    val updatedChapters = chapters.toMutableList()
                                    val updatedTopics = ch.topics.toMutableList()
                                    updatedTopics[tIdx] = topic.copy(completed = checked)
                                    updatedChapters[chIdx] = ch.copy(topics = updatedTopics)
                                    val doneCount = updatedChapters.sumOf { c -> c.topics.count { it.completed } }.toLong()
                                    scope.launch {
                                        viewModel.studyRepo.saveSyllabus(
                                            plan.id, plan.title, plan.subject,
                                            encodeChapters(updatedChapters), doneCount, plan.totalTopics
                                        )
                                    }
                                }
                            )
                            Column {
                                Text(topic.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(topic.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Practice: ${topic.practiceQuestion}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesScreen(viewModel: UltronAppViewModel) {
    val scope = rememberCoroutineScope()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("General") }
    var content by remember { mutableStateOf("") }

    val filtered = remember(notes, search) {
        if (search.isBlank()) notes
        else notes.filter {
            it.title.contains(search, ignoreCase = true) ||
                it.content.contains(search, ignoreCase = true) ||
                it.subject.contains(search, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "note_editor") {
            UltronGlassCard {
                Text(if (editingId == null) "New Study Note (Markdown)" else "Edit Note", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Markdown Content") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        scope.launch {
                            viewModel.studyRepo.saveNote(editingId, title, subject, content)
                            viewModel.ultronRepo.awardXpOnce("note_bookworm", "NOTE", "bookworm", 10L, UltronPointsPolicy.NOTE_UP, "bookworm")
                            editingId = null
                            title = ""
                            subject = "General"
                            content = ""
                        }
                    }) { Text("Save Note") }
                    if (editingId != null) {
                        TextButton(onClick = {
                            editingId = null
                            title = ""
                            content = ""
                        }) { Text("Cancel") }
                    }
                }
            }
        }

        item(key = "note_search") {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search notes...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered, key = { it.id }) { note ->
            UltronGlassCard(onClick = {
                editingId = note.id
                title = note.title
                subject = note.subject
                content = note.content
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium)
                        Text(note.subject, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(note.content, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                    }
                    IconButton(onClick = { scope.launch { viewModel.studyRepo.deleteNote(note.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete note")
                    }
                }
            }
        }
    }
}

private fun parseFlashcards(raw: String?): List<GeneratedFlashcard> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            GeneratedFlashcard(o.optString("front"), o.optString("back"), o.optString("hint"), o.optInt("box", 1), o.optBoolean("known", false))
        }
    } catch (_: Exception) { emptyList() }
}

private fun encodeFlashcards(cards: List<GeneratedFlashcard>): String {
    val arr = JSONArray()
    cards.forEach { c ->
        arr.put(JSONObject().apply {
            put("front", c.front); put("back", c.back); put("hint", c.hint); put("box", c.box); put("known", c.known)
        })
    }
    return arr.toString()
}

private fun parseQuizQuestions(raw: String?): List<GeneratedQuizQuestion> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val opts = o.optJSONArray("options") ?: JSONArray()
            GeneratedQuizQuestion(
                type = o.optString("type", "MCQ"),
                prompt = o.optString("prompt"),
                options = (0 until opts.length()).map { opts.getString(it) },
                correctAnswer = o.optString("correctAnswer"),
                explanation = o.optString("explanation")
            )
        }
    } catch (_: Exception) { emptyList() }
}

private fun encodeQuizQuestions(qs: List<GeneratedQuizQuestion>): String {
    val arr = JSONArray()
    qs.forEach { q ->
        arr.put(JSONObject().apply {
            put("type", q.type); put("prompt", q.prompt); put("options", JSONArray(q.options))
            put("correctAnswer", q.correctAnswer); put("explanation", q.explanation)
        })
    }
    return arr.toString()
}

private fun parseChapters(raw: String?): List<GeneratedSyllabusChapter> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val ch = arr.getJSONObject(i)
            val tArr = ch.optJSONArray("topics") ?: JSONArray()
            val topics = (0 until tArr.length()).map { j ->
                val t = tArr.getJSONObject(j)
                GeneratedSyllabusTopic(t.optString("title"), t.optString("summary"), t.optString("practiceQuestion"), t.optBoolean("completed", false))
            }
            GeneratedSyllabusChapter(ch.optString("chapterTitle"), topics)
        }
    } catch (_: Exception) { emptyList() }
}

private fun encodeChapters(chapters: List<GeneratedSyllabusChapter>): String {
    val arr = JSONArray()
    chapters.forEach { ch ->
        val tArr = JSONArray()
        ch.topics.forEach { t ->
            tArr.put(JSONObject().apply {
                put("title", t.title); put("summary", t.summary); put("practiceQuestion", t.practiceQuestion); put("completed", t.completed)
            })
        }
        arr.put(JSONObject().apply { put("chapterTitle", ch.chapterTitle); put("topics", tArr) })
    }
    return arr.toString()
}
