package com.example.data

import com.example.model.LearningReport
import com.example.model.QuizRecord
import com.example.model.StudyTask
import com.example.model.UserMemory
import com.example.model.UserProfile
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

data class ExtractedMemoryCandidate(
    val fact: String,
    val category: String, // CLASS, WEAK_SUBJECT, GOAL, LANGUAGE, EXAM_DATE, GENERAL
    val importance: Long
)

object UltronMemoryExtractor {

    private val SUBJECTS = listOf(
        "mathematics", "maths", "math", "algebra", "calculus", "geometry", "trigonometry",
        "physics", "chemistry", "organic chemistry", "biology", "english", "grammar",
        "coding", "python", "java", "kotlin", "computer science", "history", "geography", "economics"
    )

    fun extractCandidates(userMessage: String): List<ExtractedMemoryCandidate> {
        val text = userMessage.trim()
        if (text.length < 6) return emptyList()
        val lower = text.lowercase()
        val out = mutableListOf<ExtractedMemoryCandidate>()

        // 1. Class / Grade detection
        val classMatch = Regex("\\b(?:i am in|i'm in|studying in|in)\\s+(?:class|grade|std)\\s*([0-9]{1,2}[a-zA-Z]?)\\b", RegexOption.IGNORE_CASE).find(text)
        if (classMatch != null) {
            out.add(
                ExtractedMemoryCandidate(
                    fact = "Student is in Class ${classMatch.groupValues[1].uppercase()}",
                    category = "CLASS",
                    importance = 5L
                )
            )
        }

        // 2. Weak subject detection
        if (Regex("\\b(weak in|struggling with|hardest subject|find .* hard|confused about|difficult for me|need help in)\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower)) {
            val matchedSubject = SUBJECTS.firstOrNull { it in lower }
            val fact = if (matchedSubject != null) {
                "Needs extra step-by-step support in ${matchedSubject.replaceFirstChar { it.uppercase() }}"
            } else {
                "Mentioned difficulty with: ${text.take(90)}"
            }
            out.add(ExtractedMemoryCandidate(fact = fact, category = "WEAK_SUBJECT", importance = 5L))
        }

        // 3. Goal / Competitive exam detection
        val goalMatch = Regex("\\b(preparing for|aiming for|my goal is to|want to score|target(?:ing)?|jee|neet|boards?|olympiad|sat)\\b([^.?!]*)", RegexOption.IGNORE_CASE).find(text)
        if (goalMatch != null) {
            val snippet = text.substring(goalMatch.range.first).take(110).trim()
            out.add(
                ExtractedMemoryCandidate(
                    fact = "Study goal: $snippet",
                    category = "GOAL",
                    importance = 4L
                )
            )
        }

        // 4. Exam date detection
        val examMatch = Regex("\\b(exam(?:s)? (?:is |are )?(?:on|in|next)|test on|boards? in)\\s+([A-Za-z0-9 ,/-]{3,40})", RegexOption.IGNORE_CASE).find(text)
        if (examMatch != null) {
            out.add(
                ExtractedMemoryCandidate(
                    fact = "Upcoming exam schedule: ${examMatch.value.trim()}",
                    category = "EXAM_DATE",
                    importance = 5L
                )
            )
        }

        // 5. Preferred language detection
        val langMatch = Regex("\\b(?:explain|reply|teach|speak|answer) in (english|hindi|telugu|tamil|kannada|malayalam|marathi|bengali)\\b", RegexOption.IGNORE_CASE).find(text)
        if (langMatch != null) {
            val lang = langMatch.groupValues[1].replaceFirstChar { it.uppercase() }
            out.add(
                ExtractedMemoryCandidate(
                    fact = "Prefers explanations in $lang",
                    category = "LANGUAGE",
                    importance = 4L
                )
            )
        }

        return out.distinctBy { it.category + ":" + it.fact.lowercase() }.take(3)
    }

    fun buildMemorySystemBlock(memories: List<UserMemory>, maxItems: Int = 8): String {
        if (memories.isEmpty()) return ""
        val top = memories
            .sortedWith(compareByDescending<UserMemory> { it.importance }.thenByDescending { it.updatedAt?.seconds ?: 0L })
            .take(maxItems)
        return buildString {
            appendLine("REMEMBERED STUDENT CONTEXT (use silently to personalize teaching; do not dump raw list unless asked):")
            top.forEach { m ->
                appendLine("- [${m.category}] ${m.fact}")
            }
        }
    }

    fun currentWeekKey(date: LocalDate = LocalDate.now()): String {
        val wf = WeekFields.of(Locale.US)
        val week = date.get(wf.weekOfWeekBasedYear())
        val year = date.get(wf.weekBasedYear())
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun generateWeeklyReport(
        uid: String,
        profile: UserProfile?,
        memories: List<UserMemory>,
        recentPrompts: List<String>,
        quizzes: List<QuizRecord>,
        tasks: List<StudyTask>,
        completedFocusCount: Int
    ): LearningReport {
        val weekKey = currentWeekKey()
        val topicTokens = mutableSetOf<String>()
        tasks.take(10).forEach { if (it.subject.isNotBlank()) topicTokens.add(it.subject) }
        quizzes.take(8).forEach { if (it.subject.isNotBlank()) topicTokens.add(it.subject) }
        recentPrompts.take(12).forEach { prompt ->
            SUBJECTS.firstOrNull { prompt.lowercase().contains(it) }?.let {
                topicTokens.add(it.replaceFirstChar { c -> c.uppercase() })
            }
        }
        val topicsStudied = topicTokens.ifEmpty { setOf("Core Study Foundations") }.take(6).toList()

        val weakAreas = mutableListOf<String>()
        if (!profile?.hardestSubject.isNullOrBlank()) {
            weakAreas.add("${profile?.hardestSubject} (self-identified priority)")
        }
        memories.filter { it.category == "WEAK_SUBJECT" }.take(3).forEach {
            weakAreas.add(it.fact)
        }
        quizzes.filter { it.completed && it.totalQuestions > 0 && (it.score * 100 / it.totalQuestions) < 60 }
            .take(3)
            .forEach { q ->
                weakAreas.add("${q.subject.ifBlank { q.title }} (${q.score}/${q.totalQuestions} in quiz)")
            }
        val cleanWeak = weakAreas.distinct().ifEmpty { listOf("No critical weak spots flagged this week — keep testing yourself!") }

        val suggestions = mutableListOf<String>()
        val targetSubj = profile?.hardestSubject?.ifBlank { topicsStudied.first() } ?: topicsStudied.first()
        suggestions.add("Schedule one 25-minute Focus block + 5-question Exam Prep quiz on $targetSubj.")
        if (completedFocusCount < 3) {
            suggestions.add("Complete at least 3 Focus Timer sessions this week to boost retention and earn steady UP.")
        }
        if (quizzes.none { it.completed }) {
            suggestions.add("Take a short active-recall quiz in Ultron AI -> Quiz to check weak concepts early.")
        } else {
            suggestions.add("Review missed quiz explanations using Flashcards spaced repetition.")
        }

        val nick = profile?.nickname?.ifBlank { profile.fullName } ?: "Scholar"
        val summary = "Weekly snapshot for $nick ($weekKey): explored ${topicsStudied.joinToString(", ")}; " +
            "completed $completedFocusCount focus session(s) and ${quizzes.count { it.completed }} quiz(zes)."

        return LearningReport(
            id = weekKey,
            uid = uid,
            weekKey = weekKey,
            topicsStudied = topicsStudied,
            weakAreas = cleanWeak,
            suggestions = suggestions.take(4),
            summary = summary,
            sessionsCount = completedFocusCount.toLong()
        )
    }
}
