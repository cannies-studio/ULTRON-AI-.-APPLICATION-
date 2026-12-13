package com.example.ui.portal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Save
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.ui.ai.UltronSandboxView
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.Emerald
import com.example.ui.theme.SkyBlue
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SimsScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    onAskUltron: (String) -> Unit
) {
    val labs = listOf("Projectile", "Pendulum", "Ideal Gas", "Function Graph")
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    var selectedLab by remember { mutableIntStateOf(0) }
    var sandboxMode by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var simTime by remember { mutableFloatStateOf(0f) }

    var angleDeg by remember { mutableFloatStateOf(45f) }
    var velocity by remember { mutableFloatStateOf(24f) }
    var lengthM by remember { mutableFloatStateOf(1.5f) }
    var temperatureK by remember { mutableFloatStateOf(300f) }
    var slopeA by remember { mutableFloatStateOf(1f) }
    var shiftB by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playing, selectedLab) {
        while (playing) {
            delay(32L)
            simTime += 0.04f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            labs.forEachIndexed { i, title ->
                FilterChip(
                    selected = selectedLab == i,
                    onClick = {
                        selectedLab = i
                        simTime = 0f
                        playing = false
                    },
                    label = { Text(title) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !sandboxMode,
                onClick = { sandboxMode = false },
                label = { Text("Native Sim") }
            )
            FilterChip(
                selected = sandboxMode,
                onClick = { sandboxMode = true },
                label = { Text("HTML5 Live Sandbox") }
            )
        }

        if (sandboxMode) {
            val simHtml = remember(selectedLab, angleDeg, velocity, lengthM, temperatureK) {
                buildSimSandboxHtml(labs[selectedLab], angleDeg, velocity, lengthM, temperatureK)
            }
            UltronSandboxView(
                title = "${labs[selectedLab]} — Interactive Sandbox",
                htmlCode = simHtml
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF08101E))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (selectedLab) {
                    0 -> {
                        val g = 9.81f
                        val rad = angleDeg * (PI.toFloat() / 180f)
                        val vx = velocity * cos(rad)
                        val vy = velocity * sin(rad)
                        val scaleX = w / 70f
                        val scaleY = h / 45f
                        val path = Path()
                        var first = true
                        var t = 0f
                        while (t <= 6f) {
                            val x = vx * t * scaleX
                            val y = h - 20f - (vy * t - 0.5f * g * t * t) * scaleY
                            if (y > h) break
                            if (first) {
                                path.moveTo(x, y)
                                first = false
                            } else {
                                path.lineTo(x, y)
                            }
                            t += 0.08f
                        }
                        drawPath(path, SkyBlue.copy(alpha = 0.55f), style = Stroke(3f))
                        val cx = (vx * simTime * scaleX).coerceIn(0f, w)
                        val cy = (h - 20f - (vy * simTime - 0.5f * g * simTime * simTime) * scaleY).coerceIn(10f, h - 10f)
                        drawCircle(Emerald, radius = 12f, center = Offset(cx, cy))
                    }

                    1 -> {
                        val pivot = Offset(w / 2f, 26f)
                        val omega = kotlin.math.sqrt(9.81f / lengthM)
                        val thetaMax = angleDeg.coerceIn(10f, 60f) * (PI.toFloat() / 180f)
                        val theta = thetaMax * cos(omega * simTime)
                        val armPx = (lengthM * 70f).coerceIn(70f, h - 50f)
                        val bob = Offset(pivot.x + armPx * sin(theta), pivot.y + armPx * cos(theta))
                        drawLine(Color.White.copy(alpha = 0.6f), pivot, bob, strokeWidth = 4f)
                        drawCircle(SkyBlue, radius = 18f, center = bob)
                    }

                    2 -> {
                        val speed = (temperatureK / 150f).coerceIn(0.6f, 4f)
                        for (i in 0 until 18) {
                            val px = ((i * 53f + simTime * 70f * speed * ((i % 3) + 1)) % (w - 30f)) + 15f
                            val py = ((i * 89f + simTime * 55f * speed * ((i % 2) + 1)) % (h - 30f)) + 15f
                            drawCircle(if (i % 2 == 0) SkyBlue else Emerald, radius = 8f, center = Offset(px, py))
                        }
                    }

                    else -> {
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, h / 2f), Offset(w, h / 2f), 2f)
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(w / 2f, 0f), Offset(w / 2f, h), 2f)
                        val p = Path()
                        for (px in 0..w.toInt() step 4) {
                            val x = (px - w / 2f) / 35f
                            val y = slopeA * x * x + shiftB
                            val py = h / 2f - y * 25f
                            if (px == 0) p.moveTo(px.toFloat(), py) else p.lineTo(px.toFloat(), py)
                        }
                        drawPath(p, SkyBlue, style = Stroke(4f))
                    }
                }
            }
        }
        }

        UltronGlassCard {
            when (selectedLab) {
                0 -> {
                    Text("Launch Angle: ${angleDeg.roundToInt()}° · Speed: ${velocity.roundToInt()} m/s", style = MaterialTheme.typography.labelLarge)
                    Slider(value = angleDeg, onValueChange = { angleDeg = it; simTime = 0f }, valueRange = 15f..80f)
                    Slider(value = velocity, onValueChange = { velocity = it; simTime = 0f }, valueRange = 10f..40f)
                }
                1 -> {
                    Text("Pendulum Length: ${String.format("%.1f", lengthM)} m · Max Angle: ${angleDeg.roundToInt()}°", style = MaterialTheme.typography.labelLarge)
                    Slider(value = lengthM, onValueChange = { lengthM = it }, valueRange = 0.5f..3.0f)
                    Slider(value = angleDeg, onValueChange = { angleDeg = it }, valueRange = 10f..60f)
                }
                2 -> {
                    Text("Temperature: ${temperatureK.roundToInt()} K (Kinetic Energy ∝ T)", style = MaterialTheme.typography.labelLarge)
                    Slider(value = temperatureK, onValueChange = { temperatureK = it }, valueRange = 150f..600f)
                }
                else -> {
                    Text("y = ${String.format("%.1f", slopeA)}x² + ${String.format("%.1f", shiftB)}", style = MaterialTheme.typography.labelLarge)
                    Slider(value = slopeA, onValueChange = { slopeA = it }, valueRange = -2f..2f)
                    Slider(value = shiftB, onValueChange = { shiftB = it }, valueRange = -4f..4f)
                }
            }

            val currentLabTitle = labs[selectedLab]
            val currentActivityId = "sim_${currentLabTitle.lowercase().replace(" ", "_")}"
            val savedLab = activities.firstOrNull { it.id == currentActivityId }
            val simScore = (simTime * 10f).roundToInt().coerceAtLeast(10).toLong()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { playing = !playing },
                    modifier = Modifier.weight(1f).testTag("sims_play_button")
                ) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (playing) "Pause" else "Play")
                }
                OutlinedButton(
                    onClick = { playing = false; simTime = 0f },
                    modifier = Modifier.weight(0.7f)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset")
                }
                OutlinedButton(
                    onClick = { onAskUltron("Explain the formulas and physical intuition behind the $currentLabTitle simulation.") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Ask")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = if (savedLab?.xpAwarded == true) "Saved · Best ${savedLab.bestScore} · UP Claimed" else "Save Lab (+${UltronPointsPolicy.ACTIVITY_UP} UP)",
                    color = if (savedLab?.xpAwarded == true) Emerald else SkyBlue
                )
                OutlinedButton(
                    onClick = {
                        val json = JSONObject().apply {
                            put("lab", currentLabTitle)
                            put("angleDeg", angleDeg.toDouble())
                            put("velocity", velocity.toDouble())
                            put("lengthM", lengthM.toDouble())
                            put("temperatureK", temperatureK.toDouble())
                            put("slopeA", slopeA.toDouble())
                            put("shiftB", shiftB.toDouble())
                        }.toString()
                        viewModel.saveActivityAndAwardXp(
                            activityId = currentActivityId,
                            activityType = "SIM",
                            title = "$currentLabTitle Sim",
                            progressJson = json,
                            score = simScore,
                            xpAmount = 15L,
                            pointsAmount = UltronPointsPolicy.ACTIVITY_UP
                        )
                    },
                    modifier = Modifier.testTag("sims_save_progress_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save lab progress")
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun ThreeDStudioScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    onAskUltron: (String) -> Unit
) {
    val models = listOf("Cube", "Octahedron", "H2O Molecule", "Solar Orbits")
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    var selectedModel by remember { mutableIntStateOf(0) }
    var sandboxMode by remember { mutableStateOf(false) }
    var rotY by remember { mutableFloatStateOf(0.5f) }
    var rotX by remember { mutableFloatStateOf(0.35f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            models.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedModel == idx,
                    onClick = { selectedModel = idx },
                    label = { Text(label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !sandboxMode,
                onClick = { sandboxMode = false },
                label = { Text("Native 3D Canvas") }
            )
            FilterChip(
                selected = sandboxMode,
                onClick = { sandboxMode = true },
                label = { Text("HTML5 3D Sandbox") }
            )
        }

        if (sandboxMode) {
            val html3d = remember(selectedModel) { buildThreeDSandboxHtml(models[selectedModel]) }
            UltronSandboxView(
                title = "${models[selectedModel]} — 3D Studio Sandbox",
                htmlCode = html3d
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF060A12))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        rotY += dragAmount.x * 0.01f
                        rotX = (rotX + dragAmount.y * 0.01f).coerceIn(-1.4f, 1.4f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val s = 95f * zoom

                fun project(x: Float, y: Float, z: Float): Offset {
                    val x1 = x * cos(rotY) - z * sin(rotY)
                    val z1 = x * sin(rotY) + z * cos(rotY)
                    val y2 = y * cos(rotX) - z1 * sin(rotX)
                    val z2 = y * sin(rotX) + z1 * cos(rotX)
                    val depth = 4f / (4f - z2 * 0.6f)
                    return Offset(cx + x1 * s * depth, cy + y2 * s * depth)
                }

                when (selectedModel) {
                    0 -> {
                        val pts = listOf(
                            Triple(-1f, -1f, -1f), Triple(1f, -1f, -1f), Triple(1f, 1f, -1f), Triple(-1f, 1f, -1f),
                            Triple(-1f, -1f, 1f), Triple(1f, -1f, 1f), Triple(1f, 1f, 1f), Triple(-1f, 1f, 1f)
                        ).map { project(it.first, it.second, it.third) }
                        val edges = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 4 to 5, 5 to 6, 6 to 7, 7 to 4, 0 to 4, 1 to 5, 2 to 6, 3 to 7)
                        edges.forEach { (a, b) -> drawLine(SkyBlue, pts[a], pts[b], 4f) }
                        pts.forEach { drawCircle(Emerald, 7f, it) }
                    }
                    1 -> {
                        val pts = listOf(
                            Triple(0f, -1.3f, 0f), Triple(1.2f, 0f, 0f), Triple(0f, 0f, 1.2f),
                            Triple(-1.2f, 0f, 0f), Triple(0f, 0f, -1.2f), Triple(0f, 1.3f, 0f)
                        ).map { project(it.first, it.second, it.third) }
                        val edges = listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4, 5 to 1, 5 to 2, 5 to 3, 5 to 4, 1 to 2, 2 to 3, 3 to 4, 4 to 1)
                        edges.forEach { (a, b) -> drawLine(Emerald, pts[a], pts[b], 4f) }
                        pts.forEach { drawCircle(SkyBlue, 8f, it) }
                    }
                    2 -> {
                        val o = project(0f, -0.3f, 0f)
                        val h1 = project(-1.1f, 0.7f, 0.3f)
                        val h2 = project(1.1f, 0.7f, -0.3f)
                        drawLine(Color.White, o, h1, 8f)
                        drawLine(Color.White, o, h2, 8f)
                        drawCircle(Color(0xFFEF4444), 28f * zoom, o)
                        drawCircle(SkyBlue, 16f * zoom, h1)
                        drawCircle(SkyBlue, 16f * zoom, h2)
                    }
                    else -> {
                        val sun = project(0f, 0f, 0f)
                        val p1 = project(0.8f, 0f, 0.4f)
                        val p2 = project(-1.4f, 0.2f, -0.5f)
                        drawCircle(Color(0xFFF59E0B), 24f * zoom, sun)
                        drawCircle(SkyBlue.copy(alpha = 0.25f), s * 0.9f, sun, style = Stroke(2f))
                        drawCircle(Emerald.copy(alpha = 0.25f), s * 1.45f, sun, style = Stroke(2f))
                        drawCircle(SkyBlue, 10f * zoom, p1)
                        drawCircle(Emerald, 13f * zoom, p2)
                    }
                }
            }
            Text(
                "Drag to rotate 3D model",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
            )
        }
        }

        UltronGlassCard {
            val modelName = models[selectedModel]
            val modelId = "studio3d_${modelName.lowercase().replace(" ", "_")}"
            val savedModel = activities.firstOrNull { it.id == modelId }
            val inspectionScore = ((kotlin.math.abs(rotX) + kotlin.math.abs(rotY)) * 10f).roundToInt().coerceAtLeast(10).toLong()

            Text("Zoom: ${String.format("%.1f", zoom)}x", style = MaterialTheme.typography.labelLarge)
            Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 0.6f..1.6f)
            Button(
                onClick = { onAskUltron("Explain the 3D geometry and key facts of $modelName.") },
                modifier = Modifier.fillMaxWidth().testTag("studio_3d_ask_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ask Ultron About $modelName")
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = if (savedModel?.xpAwarded == true) "Saved · Best ${savedModel.bestScore} · UP Claimed" else "Save Model (+${UltronPointsPolicy.ACTIVITY_UP} UP)",
                    color = if (savedModel?.xpAwarded == true) Emerald else SkyBlue
                )
                OutlinedButton(
                    onClick = {
                        val json = JSONObject().apply {
                            put("model", modelName)
                            put("rotX", rotX.toDouble())
                            put("rotY", rotY.toDouble())
                            put("zoom", zoom.toDouble())
                        }.toString()
                        viewModel.saveActivityAndAwardXp(
                            activityId = modelId,
                            activityType = "STUDIO_3D",
                            title = "$modelName 3D",
                            progressJson = json,
                            score = inspectionScore,
                            xpAmount = 15L,
                            pointsAmount = UltronPointsPolicy.ACTIVITY_UP
                        )
                    },
                    modifier = Modifier.testTag("studio_3d_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save 3D view")
                    Spacer(Modifier.width(4.dp))
                    Text("Save View")
                }
            }
        }
    }
}

@Composable
fun GamesScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?
) {
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val savedGame = activities.firstOrNull { it.id == "game_math_speed_sprint" }
    val savedBest = savedGame?.bestScore ?: 0L

    var a by remember { mutableIntStateOf(Random.nextInt(3, 19)) }
    var b by remember { mutableIntStateOf(Random.nextInt(3, 15)) }
    var streak by remember { mutableIntStateOf(0) }
    var sandboxMode by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Pick the right answer fast to earn Game UP and save your high score!") }

    val correct = a * b
    val options = remember(a, b) {
        listOf(correct, correct + 6, (correct - 4).coerceAtLeast(1), correct + 12).shuffled()
    }

    fun handleAnswer(opt: Int) {
        if (opt == correct) {
            streak += 1
            statusText = "Correct! Streak: $streak"
            a = Random.nextInt(4, 21)
            b = Random.nextInt(3, 16)
            if (streak >= 3 || streak.toLong() > savedBest) {
                val json = JSONObject().apply {
                    put("lastStreak", streak)
                    put("upUnlocked", savedGame?.xpAwarded == true || streak >= 3)
                }.toString()
                viewModel.saveActivityAndAwardXp(
                    activityId = "game_math_speed_sprint",
                    activityType = "GAME",
                    title = "Math Speed Sprint",
                    progressJson = json,
                    score = streak.toLong(),
                    xpAmount = if (streak >= 3) 15L else 0L,
                    pointsAmount = if (streak >= 3) UltronPointsPolicy.ACTIVITY_UP else 0L
                )
            }
        } else {
            streak = 0
            statusText = "Not $opt — keep going!"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !sandboxMode,
                onClick = { sandboxMode = false },
                label = { Text("Math Speed Sprint") }
            )
            FilterChip(
                selected = sandboxMode,
                onClick = { sandboxMode = true },
                label = { Text("HTML5 Arcade Sandbox") }
            )
        }

        if (sandboxMode) {
            val arcadeHtml = remember { buildGameSandboxHtml() }
            UltronSandboxView(
                title = "Target Catcher — HTML5 Game Sandbox",
                htmlCode = arcadeHtml
            )
        } else {
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Math Speed Sprint", style = MaterialTheme.typography.headlineSmall)
                    StatusPill(
                        label = "Best: $savedBest",
                        color = if (savedGame?.xpAwarded == true) Emerald else SkyBlue
                    )
                }
                Text(
                    "Current Streak: $streak · One-time UP reward unlocks at 3 right answers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "$a × $b = ?",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.take(2).forEach { opt ->
                        Button(
                            onClick = { handleAnswer(opt) },
                            modifier = Modifier.weight(1f)
                        ) { Text(opt.toString()) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.drop(2).forEach { opt ->
                        Button(
                            onClick = { handleAnswer(opt) },
                            modifier = Modifier.weight(1f)
                        ) { Text(opt.toString()) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = Emerald)
            }
        }
    }
}

private fun buildSimSandboxHtml(
    lab: String,
    angleDeg: Float,
    velocity: Float,
    lengthM: Float,
    temperatureK: Float
): String = """
<!DOCTYPE html>
<html>
<head>
<style>
  body { margin:0; background:#08101e; color:#e2e8f0; font-family:sans-serif; display:flex; flex-direction:column; align-items:center; padding:8px; }
  canvas { border:1px solid #1e293b; border-radius:10px; background:#030712; max-width:100%; }
  .info { font-size:12px; color:#38bdf8; margin:6px 0; }
</style>
</head>
<body>
  <div class="info">$lab Sandbox · Console logs stream below</div>
  <canvas id="c" width="320" height="150"></canvas>
  <script>
    const c = document.getElementById('c'), ctx = c.getContext('2d');
    let t = 0;
    console.log('Initialized $lab simulation (angle=${angleDeg.roundToInt()}, v=${velocity.roundToInt()}, L=${String.format("%.1f", lengthM)}, T=${temperatureK.roundToInt()}K)');
    function step() {
      ctx.clearRect(0, 0, c.width, c.height);
      t += 0.04;
      const x = ((t * ${velocity.coerceIn(10f, 40f)} * 1.4) % (c.width - 20)) + 10;
      const y = c.height - 20 - Math.abs(Math.sin(t * 2.1)) * 95;
      ctx.fillStyle = '#22c55e';
      ctx.beginPath(); ctx.arc(x, y, 8, 0, Math.PI * 2); ctx.fill();
      requestAnimationFrame(step);
    }
    step();
  </script>
</body>
</html>
""".trimIndent()

private fun buildThreeDSandboxHtml(modelName: String): String = """
<!DOCTYPE html>
<html>
<head>
<style>
  body { margin:0; background:#060a12; color:#e2e8f0; font-family:sans-serif; text-align:center; padding:8px; }
  canvas { border:1px solid #1e293b; border-radius:10px; }
</style>
</head>
<body>
  <canvas id="d3" width="320" height="165"></canvas>
  <script>
    const c = document.getElementById('d3'), ctx = c.getContext('2d');
    let a = 0;
    console.log('Loaded 3D wireframe renderer for: $modelName');
    const pts = [[-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],[-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1]];
    const edges = [[0,1],[1,2],[2,3],[3,0],[4,5],[5,6],[6,7],[7,4],[0,4],[1,5],[2,6],[3,7]];
    function draw() {
      ctx.clearRect(0,0,c.width,c.height);
      a += 0.025;
      const p = pts.map(([x,y,z]) => {
        const x1 = x*Math.cos(a) - z*Math.sin(a), z1 = x*Math.sin(a) + z*Math.cos(a);
        const s = 50 / (3 - z1 * 0.5);
        return [c.width/2 + x1*s, c.height/2 + y*s];
      });
      ctx.strokeStyle = '#38bdf8'; ctx.lineWidth = 2;
      edges.forEach(([i,j]) => { ctx.beginPath(); ctx.moveTo(p[i][0],p[i][1]); ctx.lineTo(p[j][0],p[j][1]); ctx.stroke(); });
      requestAnimationFrame(draw);
    }
    draw();
  </script>
</body>
</html>
""".trimIndent()

private fun buildGameSandboxHtml(): String = """
<!DOCTYPE html>
<html>
<head>
<style>
  body { margin:0; background:#08101e; color:#e2e8f0; font-family:sans-serif; text-align:center; padding:8px; }
  button { background:#38bdf8; color:#06121f; border:none; padding:6px 12px; border-radius:8px; font-weight:bold; margin-bottom:6px; }
  canvas { border:1px solid #334155; border-radius:10px; background:#020617; display:block; margin:0 auto; }
</style>
</head>
<body>
  <div>Score: <span id="sc">0</span> · <button onclick="tapTarget()">Pulse Orb</button></div>
  <canvas id="g" width="300" height="135"></canvas>
  <script>
    let score = 0, x = 40, dx = 2.6;
    const c = document.getElementById('g'), ctx = c.getContext('2d');
    console.log('HTML5 Arcade Sandbox started');
    function tapTarget() { score += 1; document.getElementById('sc').textContent = score; console.log('Score =', score); }
    function loop() {
      ctx.clearRect(0,0,c.width,c.height);
      x += dx; if (x > c.width - 16 || x < 16) dx = -dx;
      ctx.fillStyle = '#38bdf8'; ctx.beginPath(); ctx.arc(x, 68, 14, 0, Math.PI*2); ctx.fill();
      requestAnimationFrame(loop);
    }
    loop();
  </script>
</body>
</html>
""".trimIndent()
