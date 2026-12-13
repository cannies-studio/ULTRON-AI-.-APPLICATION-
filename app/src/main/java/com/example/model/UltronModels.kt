package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val SEEDED_ADMINS: Map<String, String> = mapOf(
    "bharadwajashok289@gmail.com" to "Ashok Bharadwaj",
    "manaskakkunuri55@gmail.com" to "Manas Sagar"
)

val ALLOWLISTED_ADMIN_EMAILS = SEEDED_ADMINS.keys

val DEFAULT_LIFETIME_PRO_EMAILS = setOf(
    "manaskakkunuri55@gmail.com",
    "bharadwajashok289@gmail.com",
    "pizzawasher70@gmail.com",
    "sahasraaa02@gmail.com"
)

enum class UserRole(val label: String) {
    STUDENT("Student"),
    PARENT("Parent"),
    TEACHER("Teacher"),
    PRINCIPAL("Principal"),
    ADMIN("Admin");

    companion object {
        fun safeValueOf(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class VerificationStatus(val label: String) {
    NOT_SUBMITTED("Not Submitted"),
    PENDING_REVIEW("Pending Review"),
    VERIFIED("Verified"),
    REJECTED("Rejected"),
    RESUBMISSION_REQUIRED("Resubmission Required");

    companion object {
        fun safeValueOf(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_SUBMITTED
    }
}

enum class PlanTier(val displayName: String, val defaultTokens: Long) {
    FREE("FREE", 10_000_000L),
    BASIC("BASIC", 1_000_000_000L),
    PRO("PRO", Long.MAX_VALUE / 4);

    companion object {
        fun safeValueOf(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class FocusMode(val label: String) {
    NORMAL("Normal Mode"),
    EXAM("Exam Mode");

    companion object {
        fun safeValueOf(raw: String?): FocusMode =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun safeValueOf(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class CardDensity(val label: String, val paddingDp: Int) {
    COMPACT("Compact", 12),
    COMFORTABLE("Comfortable", 16),
    SPACIOUS("Spacious", 22);

    companion object {
        fun safeValueOf(raw: String?): CardDensity =
            entries.firstOrNull { it.name == raw } ?: COMFORTABLE
    }
}

enum class FontScaleOption(val label: String, val multiplier: Float) {
    SMALL("Small", 0.92f),
    DEFAULT("Default", 1.0f),
    LARGE("Large", 1.12f);

    companion object {
        fun safeValueOf(raw: String?): FontScaleOption =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

data class AccentPreset(
    val id: String,
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

val ACCENT_PRESETS = listOf(
    AccentPreset("sky_emerald", "Sky & Emerald", "#38BDF8", "#22C55E"),
    AccentPreset("glacier_mint", "Glacier Mint", "#0EA5E9", "#10B981"),
    AccentPreset("amber_sky", "Solar Amber", "#F59E0B", "#38BDF8"),
    AccentPreset("coral_rose", "Coral Horizon", "#FB7185", "#F97316"),
    AccentPreset("cobalt_cyan", "Cobalt Cyan", "#3B82F6", "#06B6D4"),
    AccentPreset("teal_lime", "Deep Teal", "#14B8A6", "#22C55E"),
    AccentPreset("crimson_gold", "Crimson Gold", "#EF4444", "#F59E0B"),
    AccentPreset("indigo_sky", "Slate Indigo", "#6366F1", "#38BDF8"),
    AccentPreset("jade_forest", "Jade Forest", "#059669", "#34D399"),
    AccentPreset("copper_sand", "Copper Sand", "#D97706", "#FBBF24"),
    AccentPreset("arctic_blue", "Arctic Ice", "#60A5FA", "#2DD4BF"),
    AccentPreset("sunset_peach", "Sunset Glow", "#F97316", "#FB7185"),
    AccentPreset("oceanic", "Deep Ocean", "#0284C7", "#22C55E"),
    AccentPreset("graphite_gold", "Graphite Gold", "#EAB308", "#38BDF8")
)

data class BadgeSpec(
    val id: String,
    val title: String,
    val description: String
)

val ULTRON_BADGES = listOf(
    BadgeSpec("first_step", "First Step", "Complete onboarding and begin learning."),
    BadgeSpec("quiz_starter", "Quiz Starter", "Complete your first Ultron Quiz."),
    BadgeSpec("perfect_score", "Perfect Score", "Score 100% on any Ultron Quiz."),
    BadgeSpec("bookworm", "Bookworm", "Save 3 study notes or syllabus plans."),
    BadgeSpec("focus_master", "Focus Master", "Complete 5 Focus sessions."),
    BadgeSpec("flashcard_pro", "Flashcard Pro", "Master a full flashcard deck."),
    BadgeSpec("task_crusher", "Task Crusher", "Complete 5 study tasks."),
    BadgeSpec("streak_7", "7-Day Streak", "Maintain a 7-day learning streak."),
    BadgeSpec("streak_30", "30-Day Streak", "Maintain a 30-day learning streak."),
    BadgeSpec("syllabus_explorer", "Syllabus Explorer", "Scan and track a syllabus."),
    BadgeSpec("homework_hero", "Homework Hero", "Solve a homework question with Ultron AI.")
)

fun adaptiveGuidanceForMarks(marksObtained: Int?, marksMax: Int?): String {
    if (marksObtained == null || marksMax == null || marksMax <= 0) {
        return "Balanced explanations with clear intuition, worked steps, and one check-yourself prompt."
    }
    val pct = (marksObtained.toFloat() / marksMax.toFloat()) * 100f
    return when {
        pct <= 35f -> "Foundational small steps: warm encouragement, break ideas into bite-sized pieces, check prerequisite concepts gently, never judge."
        pct <= 50f -> "Worked examples and guided practice: walk through a complete example step-by-step before giving a similar guided problem."
        pct <= 70f -> "Balanced concepts and exercises: pair conceptual clarity with medium practice exercises and highlight common pitfalls."
        pct <= 85f -> "Deeper challenges: emphasize proof intuition, multi-concept links, and timed challenge questions."
        else -> "Exam-level mastery: focus on edge cases, optimization, competitive-exam rigor, and concise high-yield synthesis."
    }
}

enum class UltronPersona(
    val id: String,
    val displayName: String,
    val systemGuidance: String
) {
    FRIENDLY_EXPLAINER(
        "friendly_explainer",
        "Friendly Explainer",
        "Explain warmly using everyday analogies, clear numbered steps, and gentle check-in questions."
    ),
    MATH_TUTOR(
        "math_tutor",
        "Math Tutor",
        "Show exact formulas, step-by-step algebraic/calculus working in clean LaTeX/math notation, verify intermediate steps, and state final answers clearly."
    ),
    SCIENCE_TUTOR(
        "science_tutor",
        "Science Tutor",
        "Connect core laws of Physics, Chemistry, and Biology to real-world experiments, units, diagrams, and clear cause-and-effect reasoning."
    ),
    ENGLISH_COACH(
        "english_coach",
        "English Coach",
        "Improve grammar, clarity, vocabulary, essay structure, and comprehension with constructive examples."
    ),
    CODING_MENTOR(
        "coding_mentor",
        "Coding Mentor",
        "Teach clean algorithms, trace edge cases, provide syntax-highlighted runnable code, or complete single-file HTML/CSS/JS simulations when asked for interactive apps/games."
    ),
    EXAM_PREP(
        "exam_prep",
        "Exam Prep",
        "Focus on high-yield board/competitive exam patterns, common traps, time-saving heuristics, marking schemes, and quick practice questions."
    );

    companion object {
        fun safeValueOf(raw: String?): UltronPersona =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: FRIENDLY_EXPLAINER
    }
}

enum class RequestCategory(val id: String, val label: String) {
    CODING("CODING", "Coding"),
    REASONING_MATHS("REASONING_MATHS", "Reasoning & Maths"),
    CREATIVE("CREATIVE", "Creative"),
    VISION("VISION", "Vision"),
    GENERAL("GENERAL", "General");

    companion object {
        fun safeValueOf(raw: String?): RequestCategory =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: GENERAL
    }
}

/**
 * Calibrated Ultron Points (UP) policy so steady daily activity (~8-12 UP/day)
 * earns 350 UP (~1.5 months for 1 month Basic) and 600 UP (~1.5-2 months for 1 month Pro).
 * Notice: NEVER surface "XP" to students — display "UP" / "Ultron Points" everywhere.
 */
object UltronPointsPolicy {
    const val BASIC_REDEEM_UP_COST = 350L
    const val PRO_REDEEM_UP_COST = 600L

    const val TASK_UP = 3L
    const val FOCUS_UP = 5L
    const val QUIZ_UP = 5L
    const val FLASHCARD_UP = 4L
    const val SYLLABUS_UP = 4L
    const val HOMEWORK_UP = 3L
    const val ACTIVITY_UP = 4L
    const val NOTE_UP = 2L

    fun levelFromUp(ultronPoints: Long): Int = (ultronPoints / 50L).toInt() + 1
    fun progressIntoLevel(ultronPoints: Long): Float = ((ultronPoints % 50L).toFloat() / 50f).coerceIn(0f, 1f)
    fun remainingUpInLevel(ultronPoints: Long): Long = 50L - (ultronPoints % 50L)
}

@Keep
@IgnoreExtraProperties
data class SearchSource(
    val title: String = "",
    val url: String = "",
    val snippet: String = ""
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val nickname: String = "",
    val role: String = "STUDENT",
    val schoolId: String = "pending_school",
    val schoolName: String = "",
    val className: String = "",
    val section: String = "",
    val rollNumber: String = "",
    val language: String = "English",
    val verificationStatus: String = "NOT_SUBMITTED",
    val verificationReason: String = "",
    val plan: String = "FREE",
    val tokensUsed: Long = 0L,
    val tokensLimit: Long = 10_000_000L,
    val planExpiresAt: Timestamp? = null,
    val xp: Long = 0L,
    val ultronPoints: Long = 0L,
    val streakDays: Long = 0L,
    val longestStreak: Long = 0L,
    val lastActiveDate: String = "",
    val badges: List<String> = emptyList(),
    val leaderboardOptIn: Boolean = false,
    val suspended: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val marksObtained: Long? = null,
    val marksMax: Long? = null,
    val hardestSubject: String = "",
    val selfLevel: String = "Not Sure",
    val themeMode: String = "DARK",
    val accentPreset: String = "sky_emerald",
    val customAccentHex: String = "#38BDF8",
    val wallpaperId: String = "none",
    val bgBlur: Float = 0f,
    val bgDim: Float = 0.35f,
    val fontScale: String = "DEFAULT",
    val cardDensity: String = "COMFORTABLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun tokensRemaining(): Long =
        if (plan == PlanTier.PRO.name) Long.MAX_VALUE else (tokensLimit - tokensUsed).coerceAtLeast(0L)

    fun level(): Int = UltronPointsPolicy.levelFromUp(maxOf(ultronPoints, xp / 10L))
}

@Keep
@IgnoreExtraProperties
data class PrivateVerification(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val dateOfBirth: String = "",
    val age: Long = 16L,
    val guardianConsent: Boolean = false,
    val guardianEmail: String = "",
    val idCardBase64: String? = null,
    val ocrName: String = "",
    val ocrSchool: String = "",
    val ocrIdNumber: String = "",
    val aadhaarDetected: Boolean = false,
    val matchSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class School(
    @DocumentId val id: String = "",
    val name: String = "",
    val city: String = "",
    val status: String = "PENDING",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val role: String = "STUDENT",
    val schoolId: String = "",
    val schoolName: String = "",
    val idNumber: String = "",
    val hasIdCard: Boolean = false,
    val status: String = "PENDING_REVIEW",
    val reason: String = "",
    val ocrSummary: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminNotice(
    @DocumentId val id: String = "",
    val uid: String = "",
    val noticeType: String = "TEACHER_NO_ID",
    val title: String = "",
    val message: String = "",
    val schoolId: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "New Chat",
    val subjectTag: String = "General",
    val language: String = "English",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val uid: String = "",
    val sender: String = "model",
    val text: String = "",
    val persona: String? = null,
    val category: String? = null,
    val provider: String? = null,
    val model: String? = null,
    val latencyMs: Long = 0L,
    val searchSourcesJson: String? = null,
    val sandboxHtml: String? = null,
    val diagramJson: String? = null,
    val imageBase64: String? = null,
    val imagePrompt: String? = null,
    val videoTitle: String? = null,
    val videoUrl: String? = null,
    val videoChannel: String? = null,
    val tokensCharged: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FlashcardDeck(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val subject: String = "",
    val cardsJson: String = "[]",
    val cardCount: Long = 0L,
    val masteredCount: Long = 0L,
    val xpAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val subject: String = "",
    val difficulty: String = "MEDIUM",
    val questionsJson: String = "[]",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val completed: Boolean = false,
    val xpAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyllabusPlan(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val subject: String = "",
    val chaptersJson: String = "[]",
    val completedTopics: Long = 0L,
    val totalTopics: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val subject: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val uid: String = "",
    val durationMinutes: Long = 25L,
    val mode: String = "NORMAL",
    val localDateKey: String = "",
    val status: String = "RUNNING",
    val pausedSeconds: Long = 0L,
    val xpAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val description: String = "",
    val subject: String = "General",
    val priority: String = "MEDIUM",
    val dueDateKey: String = "",
    val recurrence: String = "None",
    val completed: Boolean = false,
    val xpAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val schoolId: String = "",
    val className: String = "",
    val nickname: String = "",
    val xp: Long = 0L,
    val streakDays: Long = 0L,
    val optIn: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val plan: String = "BASIC",
    val amountInr: Long = 99L,
    val utr: String = "",
    val screenshotBase64: String? = null,
    val status: String = "PENDING",
    val rejectionReason: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "platform",
    val upiId: String = "manas.kakkunuri@fam",
    val focusMode: String = "NORMAL",
    val examEndDate: String = "",
    val freeTokens: Long = 10_000_000L,
    val basicTokens: Long = 1_000_000_000L,
    val basicFirstPrice: Long = 99L,
    val basicMonthlyPrice: Long = 199L,
    val proFirstPrice: Long = 299L,
    val proMonthlyPrice: Long = 399L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SchoolClass(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val name: String = "",
    val section: String = "",
    val subject: String = "",
    val room: String = "",
    val joinCode: String = "",
    val bannerColorHex: String = "#0284C7",
    val teacherUid: String = "",
    val teacherName: String = "",
    val memberUids: List<String> = emptyList(),
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClassPost(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val classId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val itemType: String = "STREAM",
    val title: String = "",
    val body: String = "",
    val metadataJson: String = "{}",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiarySignature(
    @DocumentId val id: String = "",
    val schoolId: String = "",
    val classId: String = "",
    val entryId: String = "",
    val signerUid: String = "",
    val signerName: String = "",
    val signerRole: String = "PARENT",
    val signatureData: String = "",
    @ServerTimestamp val signedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMedia(
    @DocumentId val id: String = "",
    val uid: String = "",
    val mediaType: String = "STUDY_IMAGE",
    val label: String = "",
    val dataBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val email: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageLog(
    @DocumentId val id: String = "",
    val uid: String = "",
    val role: String = "STUDENT",
    val schoolId: String = "",
    val feature: String = "CHAT",
    val tokensCharged: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageDaily(
    @DocumentId val dateKey: String = "",
    val totalTokens: Long = 0L,
    val activeUsers: Long = 0L,
    val newUsers: Long = 0L,
    val paymentsApproved: Long = 0L,
    val revenueInr: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityProgress(
    @DocumentId val id: String = "",
    val uid: String = "",
    val activityType: String = "SIM",
    val title: String = "",
    val progressJson: String = "{}",
    val bestScore: Long = 0L,
    val xpAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMemory(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fact: String = "",
    val category: String = "GENERAL",
    val importance: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LearningReport(
    @DocumentId val id: String = "",
    val uid: String = "",
    val weekKey: String = "",
    val topicsStudied: List<String> = emptyList(),
    val weakAreas: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val summary: String = "",
    val sessionsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TokenUsageRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val feature: String = "CHAT",
    val provider: String = "",
    val model: String = "",
    val tokensEstimated: Long = 0L,
    val tokensCharged: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnalyticsEvent(
    @DocumentId val id: String = "",
    val uid: String = "",
    val provider: String = "",
    val model: String = "",
    val category: String = "GENERAL",
    val persona: String = "FRIENDLY_EXPLAINER",
    val tokensEstimated: Long = 0L,
    val tokensCharged: Long = 0L,
    val latencyMs: Long = 0L,
    val success: Boolean = true,
    val errorCode: Long = 0L,
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlanDefinition(
    @DocumentId val name: String = "FREE",
    val monthlyTokenLimit: Long = 10_000_000L,
    val firstMonthInr: Long = 0L,
    val monthlyInr: Long = 0L,
    val upRedeemCost: Long = 0L,
    val dailyFocusNormal: Long = 2L,
    val dailyFocusExam: Long = 2L,
    val description: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

