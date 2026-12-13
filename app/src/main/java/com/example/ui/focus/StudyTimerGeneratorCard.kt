package com.example.ui.focus

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel

fun launchSystemClockStudyTimer(
    context: Context,
    durationMinutes: Int,
    label: String,
    onFeedback: (String) -> Unit
) {
    val safeSeconds = (durationMinutes.coerceIn(1, 180) * 60)
    val cleanLabel = label.trim().ifBlank { "ULTRON Study Focus" }.take(60)
    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
        putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
        putExtra(AlarmClock.EXTRA_MESSAGE, cleanLabel)
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
    }
    runCatching {
        context.startActivity(intent)
        onFeedback("Opened System Clock timer for $durationMinutes min.")
    }.onFailure {
        onFeedback("No System Clock timer app found on this device.")
    }
}

@Composable
fun StudyTimerGeneratorCard(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    canStartFocus: Boolean,
    onStartFocusBlock: (minutes: Int, blockTitle: String) -> Unit
) {
    val context = LocalContext.current
    val generatedPlan by viewModel.generatedStudyTimerPlan.collectAsStateWithLifecycle()
    val isGenerating by viewModel.generatingStudyTimer.collectAsStateWithLifecycle()

    var goalInput by remember { mutableStateOf("") }
    var totalMinutes by remember { mutableIntStateOf(90) }
    var intensity by remember { mutableStateOf("Balanced") }

    UltronGlassCard(border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Study Timer Generator", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "AI creates focus/break blocks + Android System Clock sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = goalInput,
            onValueChange = { goalInput = it },
            label = { Text("What do you want to finish? (e.g. Calculus + Physics)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("timer_gen_goal_input")
        )

        Spacer(Modifier.height(8.dp))
        Text("Total Study Window", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(45, 90, 120, 180).forEach { mins ->
                FilterChip(
                    selected = totalMinutes == mins,
                    onClick = { totalMinutes = mins },
                    label = { Text("${mins}m") }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Balanced", "Deep Focus", "Exam Sprint").forEach { mode ->
                FilterChip(
                    selected = intensity == mode,
                    onClick = { intensity = mode },
                    label = { Text(mode) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.generateStudyTimerPlan(
                    goalText = goalInput,
                    totalMinutes = totalMinutes,
                    intensity = intensity,
                    language = profile?.language ?: "English"
                )
            },
            enabled = !isGenerating,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("timer_gen_button")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Generating Study Blocks...")
            } else {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate Study Timer Plan")
            }
        }

        generatedPlan?.let { plan ->
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    plan.planTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(label = "${plan.totalMinutes} min", color = Emerald)
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.blocks.forEachIndexed { idx, block ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timer_gen_block_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${idx + 1}. ${block.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${block.focusMinutes}m focus · ${block.breakMinutes}m break · ${block.technique}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (block.goalNote.isNotBlank()) {
                                    Text(
                                        block.goalNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    launchSystemClockStudyTimer(
                                        context = context,
                                        durationMinutes = block.focusMinutes,
                                        label = "ULTRON: ${block.title}",
                                        onFeedback = { viewModel.showBanner(it) }
                                    )
                                },
                                modifier = Modifier.testTag("timer_gen_sys_btn_$idx")
                            ) {
                                Icon(
                                    Icons.Filled.AlarmAdd,
                                    contentDescription = "Set Android System Timer for block"
                                )
                            }
                            IconButton(
                                onClick = { onStartFocusBlock(block.focusMinutes, block.title) },
                                enabled = canStartFocus,
                                modifier = Modifier.testTag("timer_gen_start_btn_$idx")
                            ) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "Start generated study block",
                                    tint = Emerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
