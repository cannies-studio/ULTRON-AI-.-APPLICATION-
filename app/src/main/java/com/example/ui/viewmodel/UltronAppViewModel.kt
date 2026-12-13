package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ImageUtils
import com.example.core.UltronSecurityManager
import com.example.data.AppearanceStore
import com.example.data.CachedAppearance
import com.example.data.CachedFocusTimer
import com.example.data.GeneratedStudyTimerPlan
import com.example.data.IdOcrResult
import com.example.data.LocalSecurityState
import com.example.data.ProviderHealthSnapshot
import com.example.data.StudyAndPortalRepository
import com.example.data.UltronAiRepository
import com.example.data.UltronMemoryExtractor
import com.example.data.UltronRepository
import com.example.model.ActivityProgress
import com.example.model.AdminNotice
import com.example.model.AnalyticsEvent
import com.example.model.AuditLog
import com.example.model.ClassPost
import com.example.model.Conversation
import com.example.model.FlashcardDeck
import com.example.model.FocusMode
import com.example.model.FocusSession
import com.example.model.LeaderboardEntry
import com.example.model.LearningReport
import com.example.model.PaymentRequest
import com.example.model.PlanDefinition
import com.example.model.PlatformConfig
import com.example.model.PrivateVerification
import com.example.model.QuizRecord
import com.example.model.School
import com.example.model.SchoolClass
import com.example.model.StudyNote
import com.example.model.StudyTask
import com.example.model.SyllabusPlan
import com.example.model.TokenUsageRecord
import com.example.model.UltronPointsPolicy
import com.example.model.UsageDaily
import com.example.model.UsageLog
import com.example.model.UserMedia
import com.example.model.UserMemory
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Ready(val profile: UserProfile?) : ProfileUiState
    data class Error(val message: String) : ProfileUiState
}

class UltronAppViewModel(
    private val currentUserId: String,
    val ultronRepo: UltronRepository,
    val studyRepo: StudyAndPortalRepository,
    val aiRepo: UltronAiRepository,
    val appearanceStore: AppearanceStore
) : ViewModel() {

    val isAdmin: Boolean = ultronRepo.isCurrentUserAllowlistedAdmin()

    val isAdminFlow: StateFlow<Boolean> = ultronRepo.observeIsVerifiedAdmin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), isAdmin)

    init {
        if (isAdmin) {
            viewModelScope.launch {
                ultronRepo.ensureAdminsSeeded()
            }
        }
    }

    val profileState: StateFlow<ProfileUiState> = ultronRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, ProfileUiState> { ProfileUiState.Ready(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(ProfileUiState.Error((fsErr ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ProfileUiState.Loading)

    val privateVerification: StateFlow<PrivateVerification?> =
        ultronRepo.observePrivateVerification(currentUserId)
            .catch { if (it is CancellationException) throw it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val platformConfig: StateFlow<PlatformConfig> = ultronRepo.observePlatformConfig()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val schools: StateFlow<List<School>> = ultronRepo.observeSchools()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myPayments: StateFlow<List<PaymentRequest>> = ultronRepo.observeMyPayments(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myMedia: StateFlow<List<UserMedia>> = ultronRepo.observeMyMedia(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<Conversation>> = studyRepo.observeConversations(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcards: StateFlow<List<FlashcardDeck>> = studyRepo.observeFlashcards(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val quizzes: StateFlow<List<QuizRecord>> = studyRepo.observeQuizzes(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syllabi: StateFlow<List<SyllabusPlan>> = studyRepo.observeSyllabi(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notes: StateFlow<List<StudyNote>> = studyRepo.observeNotes(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val focusSessions: StateFlow<List<FocusSession>> = studyRepo.observeFocusSessions(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tasks: StateFlow<List<StudyTask>> = studyRepo.observeTasks(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myClasses: StateFlow<List<SchoolClass>> = studyRepo.observeMyClasses(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activities: StateFlow<List<ActivityProgress>> = studyRepo.observeActivities(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<UserMemory>> = studyRepo.observeMemories(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val learningReports: StateFlow<List<LearningReport>> = studyRepo.observeLearningReports(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val plans: StateFlow<List<PlanDefinition>> = ultronRepo.observePlans()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedAppearance: StateFlow<CachedAppearance> = appearanceStore.appearanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CachedAppearance())

    val securityState: StateFlow<LocalSecurityState> = appearanceStore.securityStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalSecurityState())

    val cachedFocusTimer: StateFlow<CachedFocusTimer> = appearanceStore.focusTimerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CachedFocusTimer())

    private val _generatedStudyTimerPlan = MutableStateFlow<GeneratedStudyTimerPlan?>(null)
    val generatedStudyTimerPlan: StateFlow<GeneratedStudyTimerPlan?> = _generatedStudyTimerPlan.asStateFlow()

    private val _generatingStudyTimer = MutableStateFlow(false)
    val generatingStudyTimer: StateFlow<Boolean> = _generatingStudyTimer.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val leaderboard: StateFlow<List<LeaderboardEntry>> = profileState.flatMapLatest { state ->
        val schoolId = (state as? ProfileUiState.Ready)?.profile?.schoolId
        if (schoolId.isNullOrBlank()) flowOf(emptyList())
        else studyRepo.observeSchoolLeaderboard(schoolId).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Admin queues (only subscribed when verified admin against /admins/{email})
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminVerificationRequests: StateFlow<List<VerificationRequest>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeVerificationRequests().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminNotices: StateFlow<List<AdminNotice>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeAdminNotices().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminPaymentRequests: StateFlow<List<PaymentRequest>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeAllPaymentRequests().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAuditLogs: StateFlow<List<AuditLog>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeAuditLogs().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminUsers: StateFlow<List<UserProfile>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeAllUsersForAdmin().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminUsageLogs: StateFlow<List<UsageLog>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeUsageLogsForAdmin().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminUsageDaily: StateFlow<List<UsageDaily>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeUsageDailyForAdmin().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAnalyticsEvents: StateFlow<List<AnalyticsEvent>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeAnalyticsEventsForAdmin().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminTokenUsage: StateFlow<List<TokenUsageRecord>> =
        isAdminFlow.flatMapLatest { admin ->
            if (admin) ultronRepo.observeTokenUsageForAdmin().catch { if (it is CancellationException) throw it; emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun providerHealthSnapshots(): List<ProviderHealthSnapshot> = aiRepo.router.healthSnapshots()

    private val _selectedClassId = MutableStateFlow<String?>(null)
    val selectedClassId: StateFlow<String?> = _selectedClassId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedClassItems: StateFlow<List<ClassPost>> =
        combine(myClasses, _selectedClassId) { classes, selId ->
            classes.firstOrNull { it.id == selId } ?: classes.firstOrNull()
        }.flatMapLatest { cls ->
            if (cls == null) flowOf(emptyList())
            else studyRepo.observeClassItems(cls.id, currentUserId).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun selectClass(classId: String) {
        _selectedClassId.value = classId
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun saveAppearance(updated: CachedAppearance, syncCloud: Boolean = true) {
        viewModelScope.launch {
            appearanceStore.saveAppearance(updated)
            if (syncCloud) {
                ultronRepo.syncAppearanceToProfile(updated)
            }
        }
    }

    fun updateLanguage(language: String) {
        viewModelScope.launch {
            ultronRepo.updateLanguage(language)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun updateLearningCard(obtained: Long?, max: Long?, subject: String, level: String) {
        viewModelScope.launch {
            ultronRepo.updateLearningCard(obtained, max, subject, level)
                .onSuccess { _statusBanner.value = "Learning profile saved for adaptive Ultron guidance." }
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    suspend fun scanIdWithGemini(
        bitmap: Bitmap,
        name: String,
        school: String,
        idNumber: String
    ): Result<IdOcrResult> = aiRepo.ocrIdCard(bitmap, name, school, idNumber)

    fun submitOnboarding(
        fullName: String,
        nickname: String,
        role: String,
        schoolName: String,
        schoolCity: String,
        className: String,
        section: String,
        rollNumber: String,
        dateOfBirth: String,
        age: Long,
        guardianConsent: Boolean,
        guardianEmail: String,
        contactEmail: String,
        language: String,
        idCardBitmap: Bitmap?,
        ocrResult: IdOcrResult?,
        skippedTeacherId: Boolean,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val base64 = idCardBitmap?.let { ImageUtils.compressToBase64(it, 220_000) }
            val result = ultronRepo.completeOnboarding(
                fullName = fullName,
                nickname = nickname,
                role = role,
                schoolName = schoolName,
                schoolCity = schoolCity,
                className = className,
                section = section,
                rollNumber = rollNumber,
                dateOfBirth = dateOfBirth,
                age = age,
                guardianConsent = guardianConsent,
                guardianEmail = guardianEmail,
                contactEmail = contactEmail,
                language = language,
                idCardBase64 = base64,
                ocrResult = ocrResult,
                skippedTeacherId = skippedTeacherId
            )
            onDone(result)
        }
    }

    fun dailyFocusLimit(profile: UserProfile?, config: PlatformConfig): Int {
        val mode = FocusMode.safeValueOf(config.focusMode)
        if (mode == FocusMode.NORMAL) return 2
        return when (profile?.plan) {
            "PRO" -> 10
            "BASIC" -> 5
            else -> 2
        }
    }

    fun usedFocusToday(sessions: List<FocusSession>): Int {
        val today = LocalDate.now().toString()
        return sessions.count { it.localDateKey == today && it.status != "CANCELLED" }
    }

    fun saveActivityAndAwardXp(
        activityId: String,
        activityType: String,
        title: String,
        progressJson: String,
        score: Long,
        xpAmount: Long = 15L,
        pointsAmount: Long = UltronPointsPolicy.ACTIVITY_UP
    ) {
        viewModelScope.launch {
            studyRepo.saveActivityProgress(
                activityId = activityId,
                activityType = activityType,
                title = title,
                progressJson = progressJson,
                score = score,
                markXpAwarded = false
            ).onSuccess { alreadyAwarded ->
                if (!alreadyAwarded) {
                    val cleanPoints = pointsAmount.coerceIn(0L, 25L)
                    ultronRepo.awardXpOnce(
                        ledgerId = "act_${activityId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)}",
                        sourceType = activityType,
                        sourceId = activityId,
                        xpAmount = xpAmount.coerceIn(0L, 50L),
                        pointsAmount = cleanPoints
                    ).onSuccess { awardedNow ->
                        if (awardedNow) {
                            studyRepo.saveActivityProgress(
                                activityId = activityId,
                                activityType = activityType,
                                title = title,
                                progressJson = progressJson,
                                score = score,
                                markXpAwarded = true
                            )
                            _statusBanner.value = "Saved $title (+$cleanPoints UP)!"
                        }
                    }
                } else {
                    _statusBanner.value = "Progress & high score saved for $title."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save activity progress."
            }
        }
    }

    fun generateStudyTimerPlan(
        goalText: String,
        totalMinutes: Int,
        intensity: String,
        language: String
    ) {
        val cleanGoal = goalText.trim()
        if (cleanGoal.isBlank()) {
            _statusBanner.value = "Enter a study topic or goal first."
            return
        }
        viewModelScope.launch {
            _generatingStudyTimer.value = true
            ultronRepo.consumeTokensAtomically(850L, feature = "FOCUS")
                .onSuccess {
                    aiRepo.generateStudyTimerPlan(
                        goalText = cleanGoal,
                        totalAvailableMinutes = totalMinutes,
                        intensity = intensity,
                        language = language
                    ).onSuccess { plan ->
                        _generatedStudyTimerPlan.value = plan
                        _statusBanner.value = "Generated ${plan.blocks.size}-block study timer schedule."
                    }.onFailure { err ->
                        _statusBanner.value = err.localizedMessage ?: "Failed to generate study timer schedule."
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to deduct tokens."
                }
            _generatingStudyTimer.value = false
        }
    }

    fun setLocalPassword(rawPassword: String) {
        val trimmed = rawPassword.trim()
        if (trimmed.length < 6) {
            _statusBanner.value = "Passcode must be at least 6 characters."
            return
        }
        viewModelScope.launch {
            val (hash, salt) = UltronSecurityManager.hashPassword(trimmed)
            appearanceStore.saveLocalPasswordCredentials(hash, salt)
            _statusBanner.value = "Local PBKDF2 passcode saved."
        }
    }

    fun verifyLocalPassword(candidate: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val sec = securityState.value
            val now = System.currentTimeMillis()
            if (UltronSecurityManager.isLockedOut(sec.lockoutUntilMs, now)) {
                val secs = ((sec.lockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
                onResult(false, "Too many failed attempts. Locked for ${secs}s.")
                return@launch
            }
            if (!sec.hasPassword) {
                onResult(false, "No passcode configured yet.")
                return@launch
            }
            val ok = UltronSecurityManager.verifyPassword(candidate, sec.passwordHash, sec.passwordSalt)
            if (ok) {
                appearanceStore.saveLockoutState(0, 0L)
                onResult(true, "Passcode verified!")
            } else {
                val (nextFailures, lockoutUntil) = UltronSecurityManager.evaluateLockoutAfterFailure(sec.failedAttempts, now)
                appearanceStore.saveLockoutState(nextFailures, lockoutUntil)
                val msg = if (lockoutUntil > 0L) {
                    "5 failed attempts reached. Account passcode locked for 5 minutes."
                } else {
                    "Incorrect passcode (${UltronSecurityManager.MAX_FAILED_ATTEMPTS - nextFailures} attempts remaining)."
                }
                onResult(false, msg)
            }
        }
    }

    fun redeemPlanWithUp(targetPlan: String) {
        viewModelScope.launch {
            ultronRepo.redeemUltronPointsForPlan(targetPlan)
                .onSuccess {
                    _statusBanner.value = "Redeemed Ultron Points for 1 month of $targetPlan!"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to redeem Ultron Points."
                }
        }
    }

    fun saveMemory(
        memoryId: String? = null,
        fact: String,
        category: String = "GENERAL",
        importance: Long = 3L
    ) {
        viewModelScope.launch {
            studyRepo.saveMemory(memoryId, fact, category, importance)
                .onSuccess { _statusBanner.value = "Memory saved." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not save memory." }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            studyRepo.deleteMemory(memoryId)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun extractAndSaveMemories(userText: String) {
        val candidates = UltronMemoryExtractor.extractCandidates(userText)
        if (candidates.isEmpty()) return
        viewModelScope.launch {
            candidates.forEach { cand ->
                studyRepo.saveMemory(
                    memoryId = null,
                    fact = cand.fact,
                    category = cand.category,
                    importance = cand.importance
                )
            }
        }
    }

    fun refreshWeeklyLearningReport(recentPrompts: List<String> = emptyList()) {
        viewModelScope.launch {
            val prof = (profileState.value as? ProfileUiState.Ready)?.profile
            val completedFocus = focusSessions.value.count { it.status == "COMPLETED" }
            val report = UltronMemoryExtractor.generateWeeklyReport(
                uid = currentUserId,
                profile = prof,
                memories = memories.value,
                recentPrompts = recentPrompts,
                quizzes = quizzes.value,
                tasks = tasks.value,
                completedFocusCount = completedFocus
            )
            studyRepo.saveLearningReport(report)
                .onSuccess { _statusBanner.value = "Weekly Learning Report updated for ${report.weekKey}." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update weekly report." }
        }
    }

    fun exportMyDataJson(onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(ultronRepo.exportUserDataJson(currentUserId))
        }
    }

    fun deleteMyAccountData(onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ultronRepo.deleteAllUserData(currentUserId)
            if (res.isSuccess) {
                appearanceStore.clearAllLocalData()
            }
            onDone(res)
        }
    }
}
