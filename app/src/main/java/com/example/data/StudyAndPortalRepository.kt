package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.ActivityProgress
import com.example.model.ChatMessage
import com.example.model.ClassPost
import com.example.model.Conversation
import com.example.model.DiarySignature
import com.example.model.FlashcardDeck
import com.example.model.FocusSession
import com.example.model.LeaderboardEntry
import com.example.model.LearningReport
import com.example.model.QuizRecord
import com.example.model.SchoolClass
import com.example.model.StudyNote
import com.example.model.StudyTask
import com.example.model.SyllabusPlan
import com.example.model.UserMemory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudyAndPortalRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    private fun newId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"

    // --- Ultron AI Conversations ---
    fun observeConversations(userId: String): Flow<List<Conversation>> =
        db.collection("users").document(userId).collection("conversations")
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    fun observeMessages(userId: String, convId: String): Flow<List<ChatMessage>> =
        db.collection("users").document(userId)
            .collection("conversations").document(convId)
            .collection("messages")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }

    suspend fun createConversation(title: String, language: String, subjectTag: String = "General"): Result<String> = try {
        val uid = requireUserId()
        val id = newId("conv")
        db.collection("users").document(uid).collection("conversations").document(id).set(
            mapOf(
                "uid" to uid,
                "title" to title.take(160),
                "subjectTag" to subjectTag.take(60),
                "language" to language,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations")
        Result.failure(e)
    }

    suspend fun renameConversation(convId: String, newTitle: String): Result<Unit> = runSafe(OperationType.UPDATE, "conversations/$convId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("conversations").document(convId).update(
            mapOf("title" to newTitle.take(160), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun deleteConversation(convId: String): Result<Unit> = runSafe(OperationType.DELETE, "conversations/$convId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("conversations").document(convId).delete().await()
    }

    suspend fun appendMessage(
        convId: String,
        sender: String,
        text: String,
        tokensCharged: Long,
        persona: String? = null,
        category: String? = null,
        provider: String? = null,
        model: String? = null,
        latencyMs: Long = 0L,
        searchSourcesJson: String? = null,
        sandboxHtml: String? = null,
        diagramJson: String? = null,
        imageBase64: String? = null,
        imagePrompt: String? = null,
        videoTitle: String? = null,
        videoUrl: String? = null,
        videoChannel: String? = null
    ): Result<Unit> = runSafe(OperationType.CREATE, "conversations/$convId/messages") {
        val uid = requireUserId()
        val msgId = newId("msg")
        val payload = mapOf<String, Any?>(
            "uid" to uid,
            "sender" to sender,
            "text" to text.take(50000),
            "persona" to persona?.take(60),
            "category" to category?.take(40),
            "provider" to provider?.take(40),
            "model" to model?.take(80),
            "latencyMs" to latencyMs.coerceAtLeast(0L),
            "searchSourcesJson" to searchSourcesJson?.take(20000),
            "sandboxHtml" to sandboxHtml?.take(60000),
            "diagramJson" to diagramJson?.take(12000),
            "imageBase64" to imageBase64?.take(450000),
            "imagePrompt" to imagePrompt?.take(500),
            "videoTitle" to videoTitle?.take(200),
            "videoUrl" to videoUrl?.take(300),
            "videoChannel" to videoChannel?.take(120),
            "tokensCharged" to tokensCharged.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("users").document(uid)
            .collection("conversations").document(convId)
            .collection("messages").document(msgId)
            .set(payload).await()
        db.collection("users").document(uid)
            .collection("conversations").document(convId)
            .update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
    }

    // --- Memories & Weekly Learning Reports ---
    fun observeMemories(userId: String): Flow<List<UserMemory>> =
        db.collection("users").document(userId).collection("memories")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<UserMemory> { it.importance }.thenByDescending { it.updatedAt?.seconds ?: 0L })
            }

    suspend fun saveMemory(
        memoryId: String? = null,
        fact: String,
        category: String = "GENERAL",
        importance: Long = 3L
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanFact = fact.trim().take(400)
        require(cleanFact.isNotBlank()) { "Memory fact cannot be blank." }
        val validCategory = if (category in setOf("CLASS", "WEAK_SUBJECT", "GOAL", "LANGUAGE", "EXAM_DATE", "GENERAL")) {
            category
        } else {
            "GENERAL"
        }
        val clampedImportance = importance.coerceIn(1L, 5L)

        // Deduplicate on exact match when creating automatically
        if (memoryId == null) {
            val existing = db.collection("users").document(uid).collection("memories").get().await()
            val matchDoc = existing.documents.firstOrNull { doc ->
                doc.getString("fact")?.trim()?.equals(cleanFact, ignoreCase = true) == true
            }
            if (matchDoc != null) {
                matchDoc.reference.update(
                    mapOf(
                        "category" to validCategory,
                        "importance" to clampedImportance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(matchDoc.id)
            }
        }

        val id = memoryId ?: newId("mem")
        val ref = db.collection("users").document(uid).collection("memories").document(id)
        if (memoryId == null) {
            ref.set(
                mapOf(
                    "uid" to uid,
                    "fact" to cleanFact,
                    "category" to validCategory,
                    "importance" to clampedImportance,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "fact" to cleanFact,
                        "category" to validCategory,
                        "importance" to clampedImportance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "uid" to uid,
                        "fact" to cleanFact,
                        "category" to validCategory,
                        "importance" to clampedImportance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "memories")
        Result.failure(e)
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> = runSafe(OperationType.DELETE, "memories/$memoryId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("memories").document(memoryId).delete().await()
    }

    fun observeLearningReports(userId: String): Flow<List<LearningReport>> =
        db.collection("users").document(userId).collection("learningReports")
            .snapshots()
            .map { snap ->
                snap.toObjects(LearningReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.weekKey }
            }

    suspend fun saveLearningReport(report: LearningReport): Result<Unit> =
        runSafe(OperationType.WRITE, "learningReports/${report.weekKey}") {
            val uid = requireUserId()
            val docId = report.weekKey.ifBlank { "latest" }
            val ref = db.collection("users").document(uid).collection("learningReports").document(docId)
            val snap = ref.get().await()
            val basePayload = mutableMapOf<String, Any>(
                "uid" to uid,
                "weekKey" to docId.take(20),
                "topicsStudied" to report.topicsStudied.take(50),
                "weakAreas" to report.weakAreas.take(30),
                "suggestions" to report.suggestions.take(30),
                "summary" to report.summary.take(4000),
                "sessionsCount" to report.sessionsCount.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                basePayload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(basePayload).await()
            } else {
                ref.update(basePayload).await()
            }
        }

    // --- Flashcards, Quizzes, Syllabi, Notes ---
    fun observeFlashcards(userId: String): Flow<List<FlashcardDeck>> =
        db.collection("users").document(userId).collection("flashcardDecks")
            .snapshots()
            .map { snap ->
                snap.toObjects(FlashcardDeck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun saveFlashcardDeck(
        deckId: String?,
        title: String,
        subject: String,
        cardsJson: String,
        cardCount: Long,
        masteredCount: Long,
        xpAwarded: Boolean
    ): Result<String> = try {
        val uid = requireUserId()
        val id = deckId ?: newId("deck")
        val ref = db.collection("users").document(uid).collection("flashcardDecks").document(id)
        if (deckId == null) {
            ref.set(
                mapOf(
                    "uid" to uid,
                    "title" to title.take(140),
                    "subject" to subject.take(80),
                    "cardsJson" to cardsJson.take(120000),
                    "cardCount" to cardCount,
                    "masteredCount" to masteredCount,
                    "xpAwarded" to xpAwarded,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "cardsJson" to cardsJson.take(120000),
                    "masteredCount" to masteredCount,
                    "xpAwarded" to xpAwarded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "flashcardDecks")
        Result.failure(e)
    }

    suspend fun deleteFlashcardDeck(deckId: String): Result<Unit> = runSafe(OperationType.DELETE, "flashcardDecks/$deckId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("flashcardDecks").document(deckId).delete().await()
    }

    fun observeQuizzes(userId: String): Flow<List<QuizRecord>> =
        db.collection("users").document(userId).collection("quizzes")
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun saveQuiz(
        quizId: String?,
        title: String,
        subject: String,
        difficulty: String,
        questionsJson: String,
        score: Long,
        totalQuestions: Long,
        completed: Boolean,
        xpAwarded: Boolean
    ): Result<String> = try {
        val uid = requireUserId()
        val id = quizId ?: newId("quiz")
        val ref = db.collection("users").document(uid).collection("quizzes").document(id)
        if (quizId == null) {
            ref.set(
                mapOf(
                    "uid" to uid,
                    "title" to title.take(140),
                    "subject" to subject.take(80),
                    "difficulty" to difficulty,
                    "questionsJson" to questionsJson.take(160000),
                    "score" to score,
                    "totalQuestions" to totalQuestions.coerceAtLeast(1L),
                    "completed" to completed,
                    "xpAwarded" to xpAwarded,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "questionsJson" to questionsJson.take(160000),
                    "score" to score,
                    "completed" to completed,
                    "xpAwarded" to xpAwarded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "quizzes")
        Result.failure(e)
    }

    suspend fun deleteQuiz(quizId: String): Result<Unit> = runSafe(OperationType.DELETE, "quizzes/$quizId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("quizzes").document(quizId).delete().await()
    }

    fun observeSyllabi(userId: String): Flow<List<SyllabusPlan>> =
        db.collection("users").document(userId).collection("syllabi")
            .snapshots()
            .map { snap ->
                snap.toObjects(SyllabusPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun saveSyllabus(
        syllabusId: String?,
        title: String,
        subject: String,
        chaptersJson: String,
        completedTopics: Long,
        totalTopics: Long
    ): Result<String> = try {
        val uid = requireUserId()
        val id = syllabusId ?: newId("syl")
        val ref = db.collection("users").document(uid).collection("syllabi").document(id)
        if (syllabusId == null) {
            ref.set(
                mapOf(
                    "uid" to uid,
                    "title" to title.take(160),
                    "subject" to subject.take(80),
                    "chaptersJson" to chaptersJson.take(160000),
                    "completedTopics" to completedTopics,
                    "totalTopics" to totalTopics,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "chaptersJson" to chaptersJson.take(160000),
                    "completedTopics" to completedTopics,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "syllabi")
        Result.failure(e)
    }

    suspend fun deleteSyllabus(syllabusId: String): Result<Unit> = runSafe(OperationType.DELETE, "syllabi/$syllabusId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("syllabi").document(syllabusId).delete().await()
    }

    fun observeNotes(userId: String): Flow<List<StudyNote>> =
        db.collection("users").document(userId).collection("notes")
            .snapshots()
            .map { snap ->
                snap.toObjects(StudyNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun saveNote(noteId: String?, title: String, subject: String, content: String): Result<Unit> =
        runSafe(OperationType.WRITE, "notes") {
            val uid = requireUserId()
            val id = noteId ?: newId("note")
            val ref = db.collection("users").document(uid).collection("notes").document(id)
            if (noteId == null) {
                ref.set(
                    mapOf(
                        "uid" to uid,
                        "title" to title.take(160).ifBlank { "Untitled Note" },
                        "subject" to subject.take(80).ifBlank { "General" },
                        "content" to content.take(100000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to title.take(160).ifBlank { "Untitled Note" },
                        "subject" to subject.take(80).ifBlank { "General" },
                        "content" to content.take(100000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

    suspend fun deleteNote(noteId: String): Result<Unit> = runSafe(OperationType.DELETE, "notes/$noteId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
    }

    // --- Focus & Tasks & Leaderboard ---
    fun observeFocusSessions(userId: String): Flow<List<FocusSession>> =
        db.collection("users").document(userId).collection("focusSessions")
            .snapshots()
            .map { snap ->
                snap.toObjects(FocusSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun createFocusSession(durationMinutes: Long, mode: String, localDateKey: String): Result<String> = try {
        val uid = requireUserId()
        val id = newId("focus")
        db.collection("users").document(uid).collection("focusSessions").document(id).set(
            mapOf(
                "uid" to uid,
                "durationMinutes" to durationMinutes.coerceIn(1L, 180L),
                "mode" to mode,
                "localDateKey" to localDateKey,
                "status" to "RUNNING",
                "pausedSeconds" to 0L,
                "xpAwarded" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "focusSessions")
        Result.failure(e)
    }

    suspend fun updateFocusSessionStatus(
        sessionId: String,
        status: String,
        pausedSeconds: Long,
        xpAwarded: Boolean
    ): Result<Unit> = runSafe(OperationType.UPDATE, "focusSessions/$sessionId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("focusSessions").document(sessionId).update(
            mapOf(
                "status" to status,
                "pausedSeconds" to pausedSeconds,
                "xpAwarded" to xpAwarded,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    fun observeTasks(userId: String): Flow<List<StudyTask>> =
        db.collection("users").document(userId).collection("tasks")
            .snapshots()
            .map { snap ->
                snap.toObjects(StudyTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.dueDateKey }
            }

    suspend fun addTask(
        title: String,
        description: String,
        subject: String,
        priority: String,
        dueDateKey: String,
        recurrence: String
    ): Result<Unit> = runSafe(OperationType.CREATE, "tasks") {
        val uid = requireUserId()
        val id = newId("task")
        db.collection("users").document(uid).collection("tasks").document(id).set(
            mapOf(
                "uid" to uid,
                "title" to title.take(160),
                "description" to description.take(1000),
                "subject" to subject.take(80).ifBlank { "General" },
                "priority" to priority,
                "dueDateKey" to dueDateKey,
                "recurrence" to recurrence,
                "completed" to false,
                "xpAwarded" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun toggleTaskCompleted(task: StudyTask): Result<Unit> =
        runSafe(OperationType.UPDATE, "tasks/${task.id}") {
            val uid = requireUserId()
            val next = !task.completed
            db.collection("users").document(uid).collection("tasks").document(task.id).update(
                mapOf(
                    "completed" to next,
                    "xpAwarded" to (task.xpAwarded || next),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun deleteTask(taskId: String): Result<Unit> = runSafe(OperationType.DELETE, "tasks/$taskId") {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("tasks").document(taskId).delete().await()
    }

    fun observeSchoolLeaderboard(schoolId: String): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboardEntries")
            .whereEqualTo("schoolId", schoolId)
            .whereEqualTo("optIn", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.xp }
            }

    suspend fun updateLeaderboardOptIn(
        schoolId: String,
        className: String,
        nickname: String,
        xp: Long,
        streakDays: Long,
        optIn: Boolean
    ): Result<Unit> = runSafe(OperationType.WRITE, "leaderboardEntries") {
        val uid = requireUserId()
        db.collection("leaderboardEntries").document(uid).set(
            mapOf(
                "uid" to uid,
                "schoolId" to schoolId,
                "className" to className,
                "nickname" to nickname.take(50).ifBlank { "Learner" },
                "xp" to xp,
                "streakDays" to streakDays,
                "optIn" to optIn,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("users").document(uid).update(
            mapOf(
                "leaderboardOptIn" to optIn,
                "nickname" to nickname.take(50),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Interactive Sims, 3D Studio & Games Activity Progress ---
    fun observeActivities(userId: String): Flow<List<ActivityProgress>> =
        db.collection("users").document(userId).collection("activity")
            .snapshots()
            .map { snap ->
                snap.toObjects(ActivityProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun saveActivityProgress(
        activityId: String,
        activityType: String,
        title: String,
        progressJson: String,
        score: Long,
        markXpAwarded: Boolean = false
    ): Result<Boolean> = try {
        val uid = requireUserId()
        val safeId = activityId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { newId("act") }
        val ref = db.collection("users").document(uid).collection("activity").document(safeId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "uid" to uid,
                    "activityType" to activityType,
                    "title" to title.take(140).ifBlank { safeId },
                    "progressJson" to progressJson.take(50000),
                    "bestScore" to score.coerceAtLeast(0L),
                    "xpAwarded" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (markXpAwarded) {
                ref.update(
                    mapOf(
                        "xpAwarded" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(false)
        } else {
            val prevBest = snap.getLong("bestScore") ?: 0L
            val prevAwarded = snap.getBoolean("xpAwarded") ?: false
            ref.update(
                mapOf(
                    "title" to title.take(140).ifBlank { safeId },
                    "progressJson" to progressJson.take(50000),
                    "bestScore" to maxOf(prevBest, score.coerceAtLeast(0L)),
                    "xpAwarded" to (prevAwarded || markXpAwarded),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(prevAwarded)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "activity/$activityId")
        Result.failure(e)
    }

    // --- Student Portal, Attendance, Online Classes, Classboard, Digital Diary ---
    fun observeMyClasses(userId: String): Flow<List<SchoolClass>> =
        db.collection("classes")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(SchoolClass::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun createSchoolClass(
        schoolId: String,
        name: String,
        section: String,
        subject: String,
        room: String,
        teacherName: String,
        bannerColorHex: String = "#0284C7"
    ): Result<String> = try {
        val uid = requireUserId()
        val classId = newId("cls")
        val joinCode = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        db.collection("classes").document(classId).set(
            mapOf(
                "schoolId" to schoolId,
                "name" to name.take(120),
                "section" to section.take(40),
                "subject" to subject.take(80),
                "room" to room.take(40),
                "joinCode" to joinCode,
                "bannerColorHex" to bannerColorHex,
                "teacherUid" to uid,
                "teacherName" to teacherName.take(120),
                "memberUids" to listOf(uid),
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(joinCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classes")
        Result.failure(e)
    }

    suspend fun joinClassByCode(schoolId: String, joinCode: String): Result<String> = try {
        val uid = requireUserId()
        val matches = db.collection("classes")
            .whereEqualTo("schoolId", schoolId)
            .whereEqualTo("joinCode", joinCode.trim().uppercase())
            .get().await()
        val doc = matches.documents.firstOrNull()
            ?: return Result.failure(IllegalArgumentException("No class found in your school with code $joinCode"))
        val existingMembers = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (uid !in existingMembers) {
            doc.reference.update(
                mapOf(
                    "memberUids" to (existingMembers + uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(doc.getString("name") ?: "Class")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "classes/join")
        Result.failure(e)
    }

    fun observeClassItems(classId: String, userId: String): Flow<List<ClassPost>> =
        db.collection("classes").document(classId).collection("items")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ClassPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun postClassItem(
        schoolClass: SchoolClass,
        authorName: String,
        itemType: String,
        title: String,
        body: String,
        metadataJson: String = "{}",
        status: String = "ACTIVE"
    ): Result<String> = try {
        val uid = requireUserId()
        val id = newId("item")
        db.collection("classes").document(schoolClass.id)
            .collection("items").document(id)
            .set(
                mapOf(
                    "schoolId" to schoolClass.schoolId,
                    "classId" to schoolClass.id,
                    "authorUid" to uid,
                    "authorName" to authorName.take(120),
                    "teacherUid" to schoolClass.teacherUid,
                    "memberUids" to schoolClass.memberUids,
                    "itemType" to itemType,
                    "title" to title.take(160),
                    "body" to body.take(20000),
                    "metadataJson" to metadataJson.take(100000),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classes/${schoolClass.id}/items")
        Result.failure(e)
    }

    suspend fun updateClassItemStatus(classId: String, itemId: String, status: String, metadataJson: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "classes/$classId/items/$itemId") {
            db.collection("classes").document(classId)
                .collection("items").document(itemId)
                .update(
                    mapOf(
                        "status" to status,
                        "metadataJson" to metadataJson.take(100000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    fun observeDiarySignatures(classId: String, entryId: String): Flow<List<DiarySignature>> =
        db.collection("classes").document(classId)
            .collection("items").document(entryId)
            .collection("signatures")
            .snapshots()
            .map { snap ->
                snap.toObjects(DiarySignature::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun signDiaryEntryAsParent(
        schoolClass: SchoolClass,
        entryId: String,
        signerName: String,
        signatureData: String
    ): Result<Unit> = runSafe(OperationType.CREATE, "classes/${schoolClass.id}/items/$entryId/signatures") {
        val uid = requireUserId()
        val sigId = newId("sig")
        db.collection("classes").document(schoolClass.id)
            .collection("items").document(entryId)
            .collection("signatures").document(sigId)
            .set(
                mapOf(
                    "schoolId" to schoolClass.schoolId,
                    "classId" to schoolClass.id,
                    "entryId" to entryId,
                    "signerUid" to uid,
                    "signerName" to signerName.take(120),
                    "signerRole" to "PARENT",
                    "signatureData" to signatureData.take(100000),
                    "signedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    private inline fun runSafe(
        op: OperationType,
        path: String,
        block: () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
