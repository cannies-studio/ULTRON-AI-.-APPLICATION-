package com.example.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.UltronStrings
import com.example.data.CachedAppearance
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.model.VerificationStatus
import com.example.model.adaptiveGuidanceForMarks
import com.example.ui.components.MainTab
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.formatTokenCount
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel
import java.time.LocalDate

@Composable
fun HomeScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    appearance: CachedAppearance,
    strings: UltronStrings,
    onNavigateTab: (MainTab) -> Unit
) {
    val tasks by viewModel.tasks.collectAsState()
    val classes by viewModel.myClasses.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val quizzes by viewModel.quizzes.collectAsState()
    val learningReports by viewModel.learningReports.collectAsState()

    val displayName = profile?.nickname?.ifBlank { profile.fullName } ?: "Scholar"
    val verification = VerificationStatus.safeValueOf(profile?.verificationStatus)
    val tokensLeft = profile?.tokensRemaining() ?: 0L
    val tokensStr = formatTokenCount(tokensLeft, strings.unlimitedLabel)

    val todayKey = remember { LocalDate.now().toString() }
    val pendingToday = tasks.filter { !it.completed && it.dueDateKey <= todayKey }

    var editingLearning by remember { mutableStateOf(false) }
    var obtainedText by remember(profile?.marksObtained) { mutableStateOf(profile?.marksObtained?.toString().orEmpty()) }
    var maxText by remember(profile?.marksMax) { mutableStateOf(profile?.marksMax?.toString() ?: "100") }
    var hardestSubject by remember(profile?.hardestSubject) { mutableStateOf(profile?.hardestSubject.orEmpty()) }
    var selfLevel by remember(profile?.selfLevel) { mutableStateOf(profile?.selfLevel ?: "Not Sure") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${strings.heyGreeting}, $displayName",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("home_greeting_text")
            )
            Text(
                text = "${profile?.role ?: "STUDENT"} · ${profile?.schoolName?.ifBlank { "ULTRON Workspace" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (verification != VerificationStatus.VERIFIED) {
            item {
                val color = if (verification == VerificationStatus.REJECTED) CoralError else AmberWarning
                UltronGlassCard(border = BorderStroke(1.dp, color.copy(alpha = 0.5f))) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = color)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Account Status: ${verification.label}", style = MaterialTheme.typography.titleSmall, color = color)
                            Text(
                                profile?.verificationReason?.ifBlank {
                                    "Your personal Ultron AI & study tools are active now. School portal approvals complete once reviewed by an Admin."
                                } ?: "",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        item {
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (tokensStr == strings.unlimitedLabel) {
                                "${strings.unlimitedLabel} (${profile?.plan ?: "PRO"})"
                            } else {
                                "$tokensStr ${strings.tokensLeftLabel}"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("home_tokens_left")
                        )
                        Text("Plan: ${profile?.plan ?: "FREE"}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { onNavigateTab(MainTab.PLANS) }) {
                        Text("Plans")
                    }
                }
                if (profile != null && profile.plan != "PRO" && profile.tokensLimit > 0L) {
                    Spacer(Modifier.height(8.dp))
                    val ratio = (tokensLeft.toFloat() / profile.tokensLimit.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (appearance.showStreakWidget) {
            item {
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = AmberWarning)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                val upTotal = profile?.ultronPoints ?: 0L
                                Text("Level ${profile?.level() ?: 1} · $upTotal UP", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${profile?.streakDays ?: 0L} day streak · ${UltronPointsPolicy.remainingUpInLevel(upTotal)} UP to Lv ${(profile?.level() ?: 1) + 1}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Button(
                            onClick = { onNavigateTab(MainTab.ULTRON_AI) },
                            modifier = Modifier.testTag("home_continue_studying_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.continueStudying)
                        }
                    }
                }
            }
        }

        item {
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Adaptive Learning Card", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { editingLearning = !editingLearning }) {
                        Text(if (editingLearning) "Close" else "Edit")
                    }
                }
                val guidance = adaptiveGuidanceForMarks(
                    profile?.marksObtained?.toInt(),
                    profile?.marksMax?.toInt()
                )
                Text(
                    text = if (profile?.marksObtained != null && profile.marksMax != null) {
                        "Recent Marks: ${profile.marksObtained}/${profile.marksMax} · Hardest: ${profile.hardestSubject.ifBlank { "General" }} · ${profile.selfLevel}"
                    } else {
                        "Optional: Add your latest marks or hardest subject so Ultron adapts pacing automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(guidance, style = MaterialTheme.typography.bodySmall, color = Emerald)

                if (editingLearning) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = obtainedText,
                            onValueChange = { obtainedText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Marks") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = { maxText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Max") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = hardestSubject,
                        onValueChange = { hardestSubject = it },
                        label = { Text("Hardest Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Beginner", "Intermediate", "Advanced", "Not Sure").forEach { lvl ->
                            FilterChip(selected = selfLevel == lvl, onClick = { selfLevel = lvl }, label = { Text(lvl) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.updateLearningCard(
                                obtained = obtainedText.toLongOrNull(),
                                max = maxText.toLongOrNull(),
                                subject = hardestSubject,
                                level = selfLevel
                            )
                            editingLearning = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Learning Card") }
                }
            }
        }

        item {
            val latestReport = learningReports.firstOrNull()
            UltronGlassCard(modifier = Modifier.testTag("home_weekly_report_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Weekly Learning Report", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = { viewModel.refreshWeeklyLearningReport() },
                        modifier = Modifier.testTag("home_refresh_report_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (latestReport == null) "Generate" else "Refresh")
                    }
                }
                if (latestReport == null) {
                    Text(
                        "Get a personalized summary of topics studied, weak areas, and study suggestions for this week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "${latestReport.weekKey} · ${latestReport.summary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (latestReport.topicsStudied.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Topics Studied: ${latestReport.topicsStudied.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (latestReport.weakAreas.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Focus Areas: ${latestReport.weakAreas.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning
                        )
                    }
                    if (latestReport.suggestions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        latestReport.suggestions.take(2).forEach { s ->
                            Text("• $s", style = MaterialTheme.typography.bodySmall, color = Emerald)
                        }
                    }
                }
            }
        }

        if (appearance.showTasksWidget) {
            item {
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("${strings.todaysTasks} (${pendingToday.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { onNavigateTab(MainTab.TASKS) }) {
                            Text("Open")
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (pendingToday.isEmpty()) {
                        Text(
                            "No pending tasks for today. Add goals in Tasks to earn +${UltronPointsPolicy.TASK_UP} UP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pendingToday.take(3).forEach { t ->
                            Text("• ${t.title} (${t.subject})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (appearance.showClassesWidget) {
            item {
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Active Classes (${classes.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(label = "${conversations.size} chats · ${quizzes.size} quizzes", color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    if (classes.isEmpty()) {
                        Text(
                            "No school classes joined yet. Open Ultron AI menu -> Student Portal to join or create a class.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        classes.take(3).forEach { c ->
                            Text("• ${c.name} (${c.subject}) · Code ${c.joinCode}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
