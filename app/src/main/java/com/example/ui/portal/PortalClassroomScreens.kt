package com.example.ui.portal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ClassPost
import com.example.model.SchoolClass
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationStatus
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.theme.parseHexColor
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

@Composable
internal fun VerificationNoticeBanner(profile: UserProfile?) {
    val status = VerificationStatus.safeValueOf(profile?.verificationStatus)
    if (status == VerificationStatus.VERIFIED) return
    val color = if (status == VerificationStatus.REJECTED) CoralError else AmberWarning
    UltronGlassCard(border = BorderStroke(1.dp, color.copy(alpha = 0.5f))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = color)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "School Verification: ${status.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = color
                )
                Text(
                    "Personal study tools work right away. School-wide portal actions sync fully once an Admin approves your account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun ClassSelectorStrip(
    classes: List<SchoolClass>,
    selectedClass: SchoolClass?,
    onSelect: (SchoolClass) -> Unit
) {
    if (classes.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        classes.take(3).forEach { cls ->
            FilterChip(
                selected = selectedClass?.id == cls.id,
                onClick = { onSelect(cls) },
                label = { Text(cls.name.ifBlank { cls.subject }) }
            )
        }
    }
}

@Composable
fun StudentPortalScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String
) {
    val classes by viewModel.myClasses.collectAsState()
    val selectedId by viewModel.selectedClassId.collectAsState()
    val items by viewModel.selectedClassItems.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedClass = classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()
    val canCreateClass = profile?.role in listOf(UserRole.TEACHER.name, UserRole.PRINCIPAL.name, UserRole.ADMIN.name)

    var portalTab by remember { mutableIntStateOf(0) }
    var joinCodeInput by remember { mutableStateOf("") }
    var showCreateClass by remember { mutableStateOf(false) }
    var newClassName by remember { mutableStateOf("") }
    var newSection by remember { mutableStateOf("A") }
    var newSubject by remember { mutableStateOf("Mathematics") }
    var newRoom by remember { mutableStateOf("101") }
    var selectedBannerHex by remember { mutableStateOf("#0284C7") }
    var postTitle by remember { mutableStateOf("") }
    var postBody by remember { mutableStateOf("") }
    var postType by remember { mutableStateOf("STREAM") }

    val bannerOptions = listOf("#0284C7", "#059669", "#D97706", "#3B82F6", "#0F766E")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            VerificationNoticeBanner(profile)
        }

        item {
            UltronGlassCard {
                Text("Classes & Join Code", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase() },
                        label = { Text("Enter 6-char Join Code") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("portal_join_code_input")
                    )
                    Button(
                        onClick = {
                            val schoolId = profile?.schoolId.orEmpty()
                            if (joinCodeInput.isNotBlank() && schoolId.isNotBlank()) {
                                scope.launch {
                                    viewModel.studyRepo.joinClassByCode(schoolId, joinCodeInput)
                                        .onSuccess { name ->
                                            joinCodeInput = ""
                                            viewModel.showBanner("Joined $name")
                                        }
                                        .onFailure { viewModel.showBanner(it.localizedMessage ?: "Failed to join") }
                                }
                            }
                        },
                        modifier = Modifier.testTag("portal_join_button")
                    ) { Text("Join") }
                }

                if (canCreateClass) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showCreateClass = !showCreateClass },
                        modifier = Modifier.testTag("portal_toggle_create_class")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showCreateClass) "Hide Create Class" else "Create a School Class")
                    }
                    if (showCreateClass) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newClassName,
                                onValueChange = { newClassName = it },
                                label = { Text("Class Name (e.g. Grade 10 Physics)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newSubject,
                                    onValueChange = { newSubject = it },
                                    label = { Text("Subject") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newSection,
                                    onValueChange = { newSection = it },
                                    label = { Text("Section") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.6f)
                                )
                                OutlinedTextField(
                                    value = newRoom,
                                    onValueChange = { newRoom = it },
                                    label = { Text("Room") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.6f)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Banner:", style = MaterialTheme.typography.bodySmall)
                                bannerOptions.forEach { hex ->
                                    Surface(
                                        onClick = { selectedBannerHex = hex },
                                        shape = CircleShape,
                                        color = parseHexColor(hex),
                                        border = if (selectedBannerHex == hex) {
                                            BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)
                                        } else null,
                                        modifier = Modifier.size(28.dp)
                                    ) {}
                                }
                            }
                            Button(
                                onClick = {
                                    if (newClassName.isNotBlank()) {
                                        scope.launch {
                                            viewModel.studyRepo.createSchoolClass(
                                                schoolId = profile?.schoolId ?: "pending_school",
                                                name = newClassName,
                                                section = newSection,
                                                subject = newSubject,
                                                room = newRoom,
                                                teacherName = profile?.fullName ?: "Teacher",
                                                bannerColorHex = selectedBannerHex
                                            ).onSuccess { code ->
                                                newClassName = ""
                                                showCreateClass = false
                                                viewModel.showBanner("Class created! Join code: $code")
                                            }.onFailure {
                                                viewModel.showBanner(it.localizedMessage ?: "Unable to create class")
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Create Class") }
                        }
                    }
                }
            }
        }

        if (classes.isEmpty()) {
            item {
                UltronGlassCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No classes yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Join a class with a teacher's join code from your school, or create one if you teach.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                ClassSelectorStrip(
                    classes = classes,
                    selectedClass = selectedClass,
                    onSelect = { viewModel.selectClass(it.id) }
                )
            }

            selectedClass?.let { cls ->
                item {
                    val bannerColor = parseHexColor(cls.bannerColorHex)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(bannerColor, bannerColor.copy(alpha = 0.65f))),
                                RoundedCornerShape(20.dp)
                            )
                            .padding(18.dp)
                    ) {
                        Column {
                            Text(
                                "${cls.name} · ${cls.section}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                "${cls.subject} · Room ${cls.room} · Code: ${cls.joinCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                "Teacher: ${cls.teacherName} · ${cls.memberUids.size} members",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                item {
                    val tabs = listOf("Stream", "Classwork", "People", "Grades")
                    TabRow(selectedTabIndex = portalTab) {
                        tabs.forEachIndexed { idx, label ->
                            Tab(
                                selected = portalTab == idx,
                                onClick = { portalTab = idx },
                                text = { Text(label) }
                            )
                        }
                    }
                }

                when (portalTab) {
                    0, 1 -> {
                        val isClasswork = portalTab == 1
                        item {
                            if (cls.teacherUid == currentUserId || !isClasswork) {
                                UltronGlassCard {
                                    Text(
                                        if (isClasswork) "Post Assignment" else "Share Announcement",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    if (isClasswork) {
                                        postType = "ASSIGNMENT"
                                        OutlinedTextField(
                                            value = postTitle,
                                            onValueChange = { postTitle = it },
                                            label = { Text("Assignment Title") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    } else {
                                        postType = "STREAM"
                                    }
                                    OutlinedTextField(
                                        value = postBody,
                                        onValueChange = { postBody = it },
                                        label = { Text(if (isClasswork) "Instructions & due date" else "Write to class...") },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 2
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            if (postBody.isNotBlank()) {
                                                scope.launch {
                                                    viewModel.studyRepo.postClassItem(
                                                        schoolClass = cls,
                                                        authorName = profile?.nickname?.ifBlank { profile.fullName } ?: "Member",
                                                        itemType = if (isClasswork) "ASSIGNMENT" else "STREAM",
                                                        title = if (isClasswork) postTitle.ifBlank { "Assignment" } else "Announcement",
                                                        body = postBody,
                                                        metadataJson = JSONObject(mapOf("points" to 100)).toString()
                                                    ).onSuccess {
                                                        postTitle = ""
                                                        postBody = ""
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (isClasswork) "Publish Assignment" else "Post to Stream") }
                                }
                            }
                        }

                        val filtered = items.filter {
                            if (isClasswork) it.itemType == "ASSIGNMENT" else it.itemType == "STREAM"
                        }
                        if (filtered.isEmpty()) {
                            item {
                                UltronGlassCard {
                                    Text(
                                        if (isClasswork) "No assignments posted yet." else "No stream announcements yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { post ->
                                val turnedIn = remember(post.metadataJson, currentUserId) {
                                    runCatching {
                                        val obj = JSONObject(post.metadataJson)
                                        val arr = obj.optJSONArray("turnedIn")
                                        var found = false
                                        if (arr != null) {
                                            for (i in 0 until arr.length()) {
                                                if (arr.getString(i) == currentUserId) found = true
                                            }
                                        }
                                        found
                                    }.getOrDefault(false)
                                }
                                UltronGlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(post.title, style = MaterialTheme.typography.titleMedium)
                                        if (isClasswork) {
                                            StatusPill(
                                                label = if (turnedIn) "Turned In" else "Assigned",
                                                color = if (turnedIn) Emerald else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        "By ${post.authorName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(post.body, style = MaterialTheme.typography.bodyMedium)
                                    if (isClasswork) {
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val obj = runCatching { JSONObject(post.metadataJson) }
                                                        .getOrElse { JSONObject() }
                                                    val list = mutableSetOf<String>()
                                                    val arr = obj.optJSONArray("turnedIn")
                                                    if (arr != null) {
                                                        for (i in 0 until arr.length()) list.add(arr.getString(i))
                                                    }
                                                    if (turnedIn) list.remove(currentUserId) else list.add(currentUserId)
                                                    obj.put("turnedIn", list.toList())
                                                    viewModel.studyRepo.updateClassItemStatus(
                                                        cls.id,
                                                        post.id,
                                                        if (!turnedIn) "TURNED_IN" else "ACTIVE",
                                                        obj.toString()
                                                    )
                                                }
                                            }
                                        ) {
                                            Text(if (turnedIn) "Unsubmit" else "Turn In")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            UltronGlassCard {
                                Text("Class Roster (${cls.memberUids.size})", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Text("Teacher: ${cls.teacherName}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                cls.memberUids.forEachIndexed { idx, uid ->
                                    Text(
                                        "${idx + 1}. Member ID: ${uid.take(10)}...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        val assignments = items.filter { it.itemType == "ASSIGNMENT" }
                        item {
                            UltronGlassCard {
                                Text("Grades & Submissions", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                if (assignments.isEmpty()) {
                                    Text(
                                        "No graded assignments recorded yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    assignments.forEach { a ->
                                        val isDone = a.metadataJson.contains(currentUserId)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(a.title, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                if (isDone) "Submitted" else "Pending",
                                                color = if (isDone) Emerald else AmberWarning,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun DigitalAttendanceScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String
) {
    val context = LocalContext.current
    val classes by viewModel.myClasses.collectAsState()
    val selectedId by viewModel.selectedClassId.collectAsState()
    val items by viewModel.selectedClassItems.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedClass = classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()
    val attendancePosts = items.filter { it.itemType == "ATTENDANCE" }
    val isTeacher = selectedClass?.teacherUid == currentUserId ||
        profile?.role in listOf(UserRole.TEACHER.name, UserRole.PRINCIPAL.name, UserRole.ADMIN.name)

    val today = LocalDate.now().toString()
    var noteText by remember { mutableStateOf("") }

    val presentCount = attendancePosts.count {
        runCatching { JSONObject(it.metadataJson).optString("status") }.getOrDefault("") in listOf("PRESENT", "ALL_PRESENT")
    }
    val pct = if (attendancePosts.isEmpty()) 0 else (presentCount * 100) / attendancePosts.size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            ClassSelectorStrip(classes, selectedClass) { viewModel.selectClass(it.id) }
        }

        item {
            UltronGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Attendance Rate", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$presentCount of ${attendancePosts.size} logged sessions ($pct%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val csv = buildString {
                                appendLine("Date,Title,Status,Note")
                                attendancePosts.forEach { p ->
                                    val st = runCatching { JSONObject(p.metadataJson).optString("status", p.status) }.getOrDefault(p.status)
                                    appendLine("\"${p.title}\",\"$st\",\"${p.body.replace("\"", "'")}\"")
                                }
                            }
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("ULTRON Attendance CSV", csv))
                            viewModel.showBanner("Attendance CSV copied to clipboard.")
                        }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Export CSV")
                    }
                }
            }
        }

        if (selectedClass == null) {
            item {
                UltronGlassCard {
                    Text(
                        "Join or create a class in Student Portal first to record digital attendance.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                UltronGlassCard {
                    Text(
                        if (isTeacher) "Mark Class Attendance ($today)" else "Submit Check-In / Excuse ($today)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Optional remark (e.g. Lab session, medical leave)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val statuses = if (isTeacher) listOf("ALL_PRESENT", "PRESENT", "ABSENT", "LATE", "EXCUSED")
                        else listOf("PRESENT", "EXCUSED")
                        statuses.take(3).forEach { st ->
                            Button(
                                onClick = {
                                    scope.launch {
                                        viewModel.studyRepo.postClassItem(
                                            schoolClass = selectedClass,
                                            authorName = profile?.fullName ?: "Member",
                                            itemType = "ATTENDANCE",
                                            title = "$today · $st",
                                            body = noteText.ifBlank { "Marked by ${profile?.nickname?.ifBlank { profile.fullName } ?: "Member"}" },
                                            metadataJson = JSONObject(mapOf("date" to today, "status" to st)).toString(),
                                            status = st
                                        ).onSuccess {
                                            noteText = ""
                                            viewModel.showBanner("Recorded attendance: $st")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(st.replace("_", " "), maxLines = 1)
                            }
                        }
                    }
                }
            }

            items(attendancePosts, key = { it.id }) { post ->
                val st = runCatching { JSONObject(post.metadataJson).optString("status", post.status) }.getOrDefault(post.status)
                val pillColor = when (st) {
                    "PRESENT", "ALL_PRESENT" -> Emerald
                    "LATE", "EXCUSED" -> AmberWarning
                    else -> CoralError
                }
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(post.title, style = MaterialTheme.typography.titleSmall)
                            Text(post.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(label = st, color = pillColor)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun OnlineClassesScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String
) {
    val context = LocalContext.current
    val classes by viewModel.myClasses.collectAsState()
    val selectedId by viewModel.selectedClassId.collectAsState()
    val items by viewModel.selectedClassItems.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedClass = classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()
    val sessions = items.filter { it.itemType == "ONLINE_CLASS" }

    var topic by remember { mutableStateOf("") }
    var meetingUrl by remember { mutableStateOf("") }
    var scheduleTime by remember { mutableStateOf("10:00 AM") }
    var sessionNotes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            UltronGlassCard {
                Text("External Video Meeting Integration", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Live video opens directly in Google Meet, Zoom, or Jitsi. ULTRON logs schedules, session notes, and join confirmations cleanly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { ClassSelectorStrip(classes, selectedClass) { viewModel.selectClass(it.id) } }

        if (selectedClass != null) {
            item {
                UltronGlassCard {
                    Text("Schedule Online Session", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Topic / Lecture Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = meetingUrl,
                        onValueChange = { meetingUrl = it },
                        label = { Text("Meet / Zoom / Jitsi URL") },
                        placeholder = { Text("https://meet.google.com/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scheduleTime,
                            onValueChange = { scheduleTime = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sessionNotes,
                            onValueChange = { sessionNotes = it },
                            label = { Text("Prep notes") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (topic.isNotBlank() && meetingUrl.startsWith("https://")) {
                                scope.launch {
                                    viewModel.studyRepo.postClassItem(
                                        schoolClass = selectedClass,
                                        authorName = profile?.fullName ?: "Instructor",
                                        itemType = "ONLINE_CLASS",
                                        title = topic,
                                        body = "$scheduleTime · $sessionNotes",
                                        metadataJson = JSONObject(mapOf("url" to meetingUrl.trim(), "time" to scheduleTime)).toString()
                                    ).onSuccess {
                                        topic = ""
                                        meetingUrl = ""
                                        sessionNotes = ""
                                    }
                                }
                            } else {
                                viewModel.showBanner("Enter a topic and valid https:// meeting URL.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Session Link") }
                }
            }

            if (sessions.isEmpty()) {
                item {
                    UltronGlassCard {
                        Text(
                            "No online class sessions scheduled yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sessions, key = { it.id }) { s ->
                    val url = runCatching { JSONObject(s.metadataJson).optString("url") }.getOrDefault("")
                    UltronGlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VideoCall, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.title, style = MaterialTheme.typography.titleMedium)
                                Text(s.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (url.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        viewModel.studyRepo.postClassItem(
                                            schoolClass = selectedClass,
                                            authorName = profile?.fullName ?: "Member",
                                            itemType = "ATTENDANCE",
                                            title = "${LocalDate.now()} · ONLINE_JOIN",
                                            body = "Joined ${s.title}",
                                            metadataJson = JSONObject(mapOf("status" to "PRESENT")).toString(),
                                            status = "PRESENT"
                                        )
                                    }
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Join Meeting & Log Check-In")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun DigitalDiaryScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String
) {
    val classes by viewModel.myClasses.collectAsState()
    val selectedId by viewModel.selectedClassId.collectAsState()
    val items by viewModel.selectedClassItems.collectAsState()
    val scope = rememberCoroutineScope()

    val selectedClass = classes.firstOrNull { it.id == selectedId } ?: classes.firstOrNull()
    val diaryEntries = items.filter { it.itemType == "DIARY" }
    val isParent = profile?.role == UserRole.PARENT.name
    val isTeacher = profile?.role in listOf(UserRole.TEACHER.name, UserRole.PRINCIPAL.name, UserRole.ADMIN.name)

    var diaryTitle by remember { mutableStateOf("") }
    var diaryBody by remember { mutableStateOf("") }
    var signerTypedName by remember { mutableStateOf(profile?.fullName.orEmpty()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            ClassSelectorStrip(classes, selectedClass) { viewModel.selectClass(it.id) }
        }

        if (selectedClass != null && isTeacher) {
            item {
                UltronGlassCard {
                    Text("New Digital Diary / Circular Entry", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = diaryTitle,
                        onValueChange = { diaryTitle = it },
                        label = { Text("Circular / Diary Heading") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = diaryBody,
                        onValueChange = { diaryBody = it },
                        label = { Text("Message for students & parents") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (diaryTitle.isNotBlank() && diaryBody.isNotBlank()) {
                                scope.launch {
                                    viewModel.studyRepo.postClassItem(
                                        schoolClass = selectedClass,
                                        authorName = profile?.fullName ?: "Teacher",
                                        itemType = "DIARY",
                                        title = diaryTitle,
                                        body = diaryBody
                                    ).onSuccess {
                                        diaryTitle = ""
                                        diaryBody = ""
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Send Diary Circular") }
                }
            }
        }

        if (diaryEntries.isEmpty()) {
            item {
                UltronGlassCard {
                    Text(
                        "No digital diary entries yet. Select a class or ask a teacher to publish a circular.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (selectedClass != null) {
            items(diaryEntries, key = { it.id }) { entry ->
                DiaryEntryCard(
                    viewModel = viewModel,
                    schoolClass = selectedClass,
                    entry = entry,
                    isParent = isParent,
                    signerTypedName = signerTypedName,
                    onSignerChange = { signerTypedName = it }
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DiaryEntryCard(
    viewModel: UltronAppViewModel,
    schoolClass: SchoolClass,
    entry: ClassPost,
    isParent: Boolean,
    signerTypedName: String,
    onSignerChange: (String) -> Unit
) {
    val signatures by remember(schoolClass.id, entry.id) {
        viewModel.studyRepo.observeDiarySignatures(schoolClass.id, entry.id)
    }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    UltronGlassCard {
        Text(entry.title, style = MaterialTheme.typography.titleMedium)
        Text(
            "From ${entry.authorName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(entry.body, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))

        if (signatures.isNotEmpty()) {
            signatures.forEach { sig ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Signed by Parent: ${sig.signerName} (${sig.signatureData.take(24)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = Emerald
                    )
                }
            }
        }

        if (isParent) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = signerTypedName,
                onValueChange = onSignerChange,
                label = { Text("Parent E-Signature (Full Name)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (signerTypedName.isNotBlank()) {
                        scope.launch {
                            viewModel.studyRepo.signDiaryEntryAsParent(
                                schoolClass = schoolClass,
                                entryId = entry.id,
                                signerName = signerTypedName,
                                signatureData = "ESIG_${signerTypedName.trim()}_${LocalDate.now()}"
                            ).onSuccess {
                                viewModel.showBanner("Parent e-signature recorded permanently.")
                            }.onFailure {
                                viewModel.showBanner(it.localizedMessage ?: "Failed to record e-signature")
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("diary_parent_sign_button")
            ) {
                Text("Sign as Parent")
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                "Only verified Parent accounts can e-sign diary circulars (enforced in Firestore rules).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
