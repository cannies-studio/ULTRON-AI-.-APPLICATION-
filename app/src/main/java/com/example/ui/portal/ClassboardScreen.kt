package com.example.ui.portal

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.parseHexColor
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class BoardStroke(
    val colorHex: String,
    val widthDp: Float,
    val points: List<Pair<Float, Float>>
)

@Composable
fun DigitalClassboardScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String,
    onAskUltron: (String) -> Unit
) {
    val classes by viewModel.myClasses.collectAsState()
    val selectedId by viewModel.selectedClassId.collectAsState()
    val items by viewModel.selectedClassItems.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedClass = classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()
    val latestBoard = items.firstOrNull { it.itemType == "CLASSBOARD" }
    val isTeacher = selectedClass?.teacherUid == currentUserId ||
        profile?.role in listOf(UserRole.TEACHER.name, UserRole.PRINCIPAL.name, UserRole.ADMIN.name)

    val strokes = remember { mutableStateListOf<BoardStroke>() }
    var currentPoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var selectedColorHex by remember { mutableStateOf("#38BDF8") }
    var studentsCanDraw by remember { mutableStateOf(true) }

    val colorPalette = listOf("#38BDF8", "#22C55E", "#F59E0B", "#EF4444", "#F8FAFC")

    LaunchedEffect(latestBoard?.id, latestBoard?.metadataJson) {
        if (latestBoard != null) {
            runCatching {
                val obj = JSONObject(latestBoard.metadataJson)
                studentsCanDraw = obj.optBoolean("studentsCanDraw", true)
                val arr = obj.optJSONArray("strokes") ?: JSONArray()
                strokes.clear()
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val ptsArr = s.getJSONArray("points")
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pt = ptsArr.getJSONArray(j)
                            add(pt.getDouble(0).toFloat() to pt.getDouble(1).toFloat())
                        }
                    }
                    strokes.add(
                        BoardStroke(
                            colorHex = s.optString("color", "#38BDF8"),
                            widthDp = s.optDouble("width", 5.0).toFloat(),
                            points = pts
                        )
                    )
                }
            }
        }
    }

    val canDraw = isTeacher || studentsCanDraw

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ClassSelectorStrip(classes, selectedClass) { viewModel.selectClass(it.id) }

        UltronGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    colorPalette.forEach { hex ->
                        Surface(
                            onClick = { selectedColorHex = hex },
                            shape = CircleShape,
                            color = parseHexColor(hex),
                            border = if (selectedColorHex == hex) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier.size(28.dp)
                        ) {}
                    }
                }
                Row {
                    IconButton(
                        onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                        enabled = canDraw && strokes.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke")
                    }
                    IconButton(
                        onClick = { strokes.clear() },
                        enabled = canDraw && strokes.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear board")
                    }
                }
            }
            if (isTeacher) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow students to draw", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = studentsCanDraw, onCheckedChange = { studentsCanDraw = it })
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF070B14))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(canDraw, selectedColorHex) {
                        if (!canDraw) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentPoints = listOf((offset.x / size.width) to (offset.y / size.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                currentPoints = currentPoints + (nx to ny)
                            },
                            onDragEnd = {
                                if (currentPoints.size >= 2) {
                                    strokes.add(BoardStroke(selectedColorHex, 5f, currentPoints))
                                }
                                currentPoints = emptyList()
                            },
                            onDragCancel = { currentPoints = emptyList() }
                        )
                    }
            ) {
                fun drawStrokeList(list: List<BoardStroke>) {
                    list.forEach { st ->
                        if (st.points.size >= 2) {
                            val path = Path().apply {
                                val p0 = st.points.first()
                                moveTo(p0.first * size.width, p0.second * size.height)
                                st.points.drop(1).forEach { p ->
                                    lineTo(p.first * size.width, p.second * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = parseHexColor(st.colorHex),
                                style = Stroke(width = st.widthDp * 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
                drawStrokeList(strokes)
                if (currentPoints.size >= 2) {
                    drawStrokeList(listOf(BoardStroke(selectedColorHex, 5f, currentPoints)))
                }
            }
            if (strokes.isEmpty() && currentPoints.isEmpty()) {
                Text(
                    text = if (canDraw) "Draw diagrams, equations, or notes here" else "View-only board",
                    color = Color.White.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val cls = selectedClass
                    if (cls == null) {
                        viewModel.showBanner("Join or create a class in Student Portal to sync your classboard.")
                        return@Button
                    }
                    scope.launch {
                        val arr = JSONArray()
                        strokes.takeLast(60).forEach { st ->
                            val ptsArr = JSONArray()
                            st.points.take(80).forEach { p ->
                                ptsArr.put(JSONArray().put(p.first.toDouble()).put(p.second.toDouble()))
                            }
                            arr.put(
                                JSONObject().apply {
                                    put("color", st.colorHex)
                                    put("width", st.widthDp.toDouble())
                                    put("points", ptsArr)
                                }
                            )
                        }
                        val meta = JSONObject().apply {
                            put("studentsCanDraw", studentsCanDraw)
                            put("strokes", arr)
                        }
                        viewModel.studyRepo.postClassItem(
                            schoolClass = cls,
                            authorName = profile?.nickname?.ifBlank { profile.fullName } ?: "Member",
                            itemType = "CLASSBOARD",
                            title = "Classboard Snapshot (${strokes.size} strokes)",
                            body = "Synced interactive whiteboard",
                            metadataJson = meta.toString()
                        ).onSuccess {
                            viewModel.showBanner("Classboard synced with class!")
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("classboard_sync_button")
            ) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync Board")
            }

            OutlinedButton(
                onClick = {
                    onAskUltron("Explain the concept sketched on our Digital Classboard (${selectedClass?.subject ?: "Science"}): ${strokes.size} diagram strokes.")
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ask Ultron")
            }
        }
    }
}
