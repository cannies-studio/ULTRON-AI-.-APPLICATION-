package com.example.ui.focus

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.CachedFocusTimer
import com.example.model.FocusMode
import com.example.model.PlatformConfig
import com.example.model.StudyTask
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun FocusScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    config: PlatformConfig
) {
    val context = LocalContext.current
    val sessions by viewModel.focusSessions.collectAsState()
    val cachedTimer by viewModel.cachedFocusTimer.collectAsState()
    val scope = rememberCoroutineScope()

    var selectedMinutes by remember { mutableIntStateOf(25) }
    var customMinutesText by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val dailyLimit = viewModel.dailyFocusLimit(profile, config)
    val usedToday = viewModel.usedFocusToday(sessions)
    val attemptsLeft = (dailyLimit - usedToday).coerceAtLeast(0)
    val modeLabel = FocusMode.safeValueOf(config.focusMode).label

    LaunchedEffect(cachedTimer.isRunning, cachedTimer.isPaused) {
        while (cachedTimer.isRunning && !cachedTimer.isPaused) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }

    val totalDurationMs = (cachedTimer.durationMinutes.coerceAtLeast(1) * 60_000L)
    val elapsedMs = if (cachedTimer.isRunning) {
        val effectiveEnd = if (cachedTimer.isPaused) cachedTimer.pauseStartedMs else nowMs
        (effectiveEnd - cachedTimer.startEpochMs - cachedTimer.accumulatedPauseMs).coerceAtLeast(0L)
    } else {
        0L
    }
    val remainingSec = ((totalDurationMs - elapsedMs).coerceAtLeast(0L) / 1000L).toInt()
    val mm = (if (cachedTimer.isRunning) remainingSec / 60 else selectedMinutes)
    val ss = if (cachedTimer.isRunning) remainingSec % 60 else 0

    fun startFocusDuration(durMinutes: Int, bannerPrefix: String? = null) {
        if (attemptsLeft <= 0) {
            viewModel.showBanner("Daily Focus limit ($dailyLimit) reached for ${profile?.plan ?: "FREE"} plan.")
            return
        }
        val dur = durMinutes.coerceIn(1, 180)
        val today = LocalDate.now().toString()
        scope.launch {
            viewModel.studyRepo.createFocusSession(dur.toLong(), config.focusMode, today)
                .onSuccess { sid ->
                    viewModel.appearanceStore.saveFocusTimer(
                        CachedFocusTimer(
                            sessionId = sid,
                            startEpochMs = System.currentTimeMillis(),
                            durationMinutes = dur,
                            isRunning = true,
                            isPaused = false,
                            accumulatedPauseMs = 0L,
                            pauseStartedMs = 0L,
                            localDateKey = today
                        )
                    )
                    if (!bannerPrefix.isNullOrBlank()) {
                        viewModel.showBanner("Started $dur min timer: $bannerPrefix")
                    }
                }
                .onFailure {
                    viewModel.showBanner(it.localizedMessage ?: "Failed to start focus session")
                }
        }
    }

    fun completeSession() {
        val sid = cachedTimer.sessionId
        val completedCount = sessions.count { it.status == "COMPLETED" } + 1
        val badge = if (completedCount >= 5) "focus_master" else null
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
        }
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(250L)
            }
        }
        scope.launch {
            if (sid.isNotBlank()) {
                viewModel.studyRepo.updateFocusSessionStatus(
                    sessionId = sid,
                    status = "COMPLETED",
                    pausedSeconds = cachedTimer.accumulatedPauseMs / 1000L,
                    xpAwarded = true
                )
                viewModel.ultronRepo.awardXpOnce(
                    ledgerId = "focus_$sid",
                    sourceType = "FOCUS",
                    sourceId = sid,
                    xpAmount = 15L,
                    pointsAmount = UltronPointsPolicy.FOCUS_UP,
                    unlockBadgeId = badge
                ).onSuccess { awarded ->
                    if (awarded) viewModel.showBanner("Focus completed! +${UltronPointsPolicy.FOCUS_UP} UP.")
                }
            }
            viewModel.appearanceStore.clearFocusTimer()
        }
    }

    LaunchedEffect(cachedTimer.isRunning, cachedTimer.isPaused, remainingSec) {
        if (cachedTimer.isRunning && !cachedTimer.isPaused && remainingSec == 0 && cachedTimer.startEpochMs > 0L) {
            completeSession()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Focus Mode · $modeLabel", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Daily attempts: $usedToday / $dailyLimit used ($attemptsLeft left)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (attemptsLeft > 0 || cachedTimer.isRunning) "$attemptsLeft left" else "Limit reached",
                        color = if (attemptsLeft > 0 || cachedTimer.isRunning) Emerald else CoralError
                    )
                }
                if (config.focusMode == FocusMode.EXAM.name && config.examEndDate.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Exam Mode active through ${config.examEndDate}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            UltronGlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = String.format("%02d:%02d", mm, ss),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("focus_timer_display")
                    )
                    Spacer(Modifier.height(8.dp))
                    val progress = if (cachedTimer.isRunning && totalDurationMs > 0) {
                        (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.height(14.dp))

                    if (!cachedTimer.isRunning) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60).forEach { min ->
                                FilterChip(
                                    selected = selectedMinutes == min && customMinutesText.isBlank(),
                                    onClick = {
                                        selectedMinutes = min
                                        customMinutesText = ""
                                    },
                                    label = { Text("${min}m") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customMinutesText,
                                onValueChange = { txt ->
                                    val digits = txt.filter { it.isDigit() }.take(3)
                                    customMinutesText = digits
                                    digits.toIntOrNull()?.let { selectedMinutes = it.coerceIn(1, 180) }
                                },
                                label = { Text("Custom minutes (1-180)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val dur = (customMinutesText.toIntOrNull() ?: selectedMinutes).coerceIn(1, 180)
                                    startFocusDuration(dur)
                                },
                                enabled = attemptsLeft > 0,
                                modifier = Modifier.height(52.dp).testTag("focus_start_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Start")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val dur = (customMinutesText.toIntOrNull() ?: selectedMinutes).coerceIn(1, 180)
                                launchSystemClockStudyTimer(
                                    context = context,
                                    durationMinutes = dur,
                                    label = "ULTRON Study Focus",
                                    onFeedback = { viewModel.showBanner(it) }
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("focus_system_timer_button")
                        ) {
                            Icon(Icons.Filled.AlarmAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Set Android System Clock Timer (${customMinutesText.toIntOrNull() ?: selectedMinutes}m)")
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val now = System.currentTimeMillis()
                                        if (cachedTimer.isPaused) {
                                            val extraPause = (now - cachedTimer.pauseStartedMs).coerceAtLeast(0L)
                                            viewModel.appearanceStore.saveFocusTimer(
                                                cachedTimer.copy(
                                                    isPaused = false,
                                                    accumulatedPauseMs = cachedTimer.accumulatedPauseMs + extraPause,
                                                    pauseStartedMs = 0L
                                                )
                                            )
                                        } else {
                                            viewModel.appearanceStore.saveFocusTimer(
                                                cachedTimer.copy(isPaused = true, pauseStartedMs = now)
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("focus_pause_button")
                            ) {
                                Icon(if (cachedTimer.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (cachedTimer.isPaused) "Resume" else "Pause")
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        if (cachedTimer.sessionId.isNotBlank()) {
                                            viewModel.studyRepo.updateFocusSessionStatus(
                                                cachedTimer.sessionId,
                                                "CANCELLED",
                                                cachedTimer.accumulatedPauseMs / 1000L,
                                                false
                                            )
                                        }
                                        viewModel.appearanceStore.clearFocusTimer()
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("focus_cancel_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Cancel")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { completeSession() },
                            modifier = Modifier.testTag("focus_complete_now_button")
                        ) {
                            Text("Finish & Claim Session UP")
                        }
                    }
                }
            }
        }

        item {
            StudyTimerGeneratorCard(
                viewModel = viewModel,
                profile = profile,
                canStartFocus = attemptsLeft > 0 && !cachedTimer.isRunning,
                onStartFocusBlock = { mins, blockTitle ->
                    startFocusDuration(mins, blockTitle)
                }
            )
        }

        item {
            Text("Recent Focus Sessions (${sessions.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (sessions.isEmpty()) {
            item {
                UltronGlassCard {
                    Text(
                        "No focus sessions recorded yet. Complete a session to earn +${UltronPointsPolicy.FOCUS_UP} UP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(sessions.take(12), key = { it.id }) { s ->
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${s.durationMinutes} min · ${s.localDateKey}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Mode: ${FocusMode.safeValueOf(s.mode).label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = s.status,
                            color = when (s.status) {
                                "COMPLETED" -> Emerald
                                "CANCELLED" -> CoralError
                                else -> AmberWarning
                            }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun TasksScreen(viewModel: UltronAppViewModel) {
    val tasks by viewModel.tasks.collectAsState()
    val scope = rememberCoroutineScope()

    val todayKey = remember { LocalDate.now().toString() }
    val tomorrowKey = remember { LocalDate.now().plusDays(1).toString() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showWeeklyView by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var subjectInput by remember { mutableStateOf("Mathematics") }
    var priority by remember { mutableStateOf("MEDIUM") }
    var dueChoice by remember { mutableStateOf(todayKey) }
    var recurrence by remember { mutableStateOf("None") }

    val tabs = listOf("Today", "Tomorrow", "Upcoming", "Completed")
    val filteredTasks = remember(tasks, selectedTab, todayKey, tomorrowKey) {
        when (selectedTab) {
            0 -> tasks.filter { !it.completed && (it.dueDateKey == todayKey || it.dueDateKey < todayKey) }
            1 -> tasks.filter { !it.completed && it.dueDateKey == tomorrowKey }
            2 -> tasks.filter { !it.completed && it.dueDateKey > tomorrowKey }
            else -> tasks.filter { it.completed }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Add Study Task", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showWeeklyView = !showWeeklyView }) {
                        Text(if (showWeeklyView) "List Only" else "Weekly Planner")
                    }
                }
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Task title (e.g. Revise Kinematics ch.3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = { subjectInput = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank()) {
                                scope.launch {
                                    viewModel.studyRepo.addTask(
                                        title = titleInput.trim(),
                                        description = "",
                                        subject = subjectInput.trim(),
                                        priority = priority,
                                        dueDateKey = dueChoice,
                                        recurrence = recurrence
                                    ).onSuccess {
                                        titleInput = ""
                                    }
                                }
                            }
                        },
                        modifier = Modifier.height(54.dp).testTag("task_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = dueChoice == todayKey, onClick = { dueChoice = todayKey }, label = { Text("Today") })
                    FilterChip(selected = dueChoice == tomorrowKey, onClick = { dueChoice = tomorrowKey }, label = { Text("Tomorrow") })
                    val nextWeek = LocalDate.now().plusDays(3).toString()
                    FilterChip(selected = dueChoice == nextWeek, onClick = { dueChoice = nextWeek }, label = { Text("+3 Days") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("None", "Daily", "Weekly").forEach { r ->
                        FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r) })
                    }
                }
            }
        }

        if (showWeeklyView) {
            item {
                UltronGlassCard {
                    Text("7-Day Schedule Strip", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (d in 0L..6L) {
                            val date = LocalDate.now().plusDays(d)
                            val key = date.toString()
                            val count = tasks.count { it.dueDateKey == key && !it.completed }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (dueChoice == key) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                onClick = { dueChoice = key }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(date.dayOfWeek.name.take(3), style = MaterialTheme.typography.labelSmall)
                                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                                    if (count > 0) {
                                        Text("$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
                }
            }
        }

        if (filteredTasks.isEmpty()) {
            item {
                UltronGlassCard {
                    Text(
                        "No tasks in ${tabs[selectedTab]}. Add a task above and earn +${UltronPointsPolicy.TASK_UP} UP on completion!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onToggle = {
                        val nextDone = !task.completed
                        val completedTotal = tasks.count { it.completed } + if (nextDone) 1 else 0
                        val badge = if (completedTotal >= 5) "task_crusher" else null
                        scope.launch {
                            viewModel.studyRepo.toggleTaskCompleted(task).onSuccess {
                                if (nextDone && !task.xpAwarded) {
                                    viewModel.ultronRepo.awardXpOnce(
                                        ledgerId = "task_${task.id}",
                                        sourceType = "TASK",
                                        sourceId = task.id,
                                        xpAmount = 10L,
                                        pointsAmount = UltronPointsPolicy.TASK_UP,
                                        unlockBadgeId = badge
                                    ).onSuccess { awarded ->
                                        if (awarded) viewModel.showBanner("Task done! +${UltronPointsPolicy.TASK_UP} UP")
                                    }
                                }
                            }
                        }
                    },
                    onDelete = { scope.launch { viewModel.studyRepo.deleteTask(task.id) } }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TaskRowCard(
    task: StudyTask,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val prioColor = when (task.priority) {
        "HIGH" -> CoralError
        "LOW" -> Emerald
        else -> AmberWarning
    }
    UltronGlassCard(border = BorderStroke(1.dp, prioColor.copy(alpha = 0.35f))) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.testTag("task_toggle_${task.id}")) {
                Icon(
                    imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Completed" else "Mark completed",
                    tint = if (task.completed) Emerald else MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = "${task.subject} · Due ${task.dueDateKey} · ${task.priority}" +
                        if (task.recurrence != "None") " · ${task.recurrence}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete task")
            }
        }
    }
}
