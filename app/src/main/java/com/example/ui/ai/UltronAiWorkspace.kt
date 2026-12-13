package com.example.ui.ai

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.UserProfile
import com.example.ui.components.UltronTopBar
import com.example.ui.portal.DigitalAttendanceScreen
import com.example.ui.portal.DigitalClassboardScreen
import com.example.ui.portal.DigitalDiaryScreen
import com.example.ui.portal.GamesScreen
import com.example.ui.portal.OnlineClassesScreen
import com.example.ui.portal.SimsScreen
import com.example.ui.portal.StudentPortalScreen
import com.example.ui.portal.ThreeDStudioScreen
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch

enum class AiDrawerTool(val title: String, val icon: ImageVector, val tag: String) {
    CHAT("Ultron AI Chat", Icons.Filled.AutoAwesome, "drawer_chat"),
    FLASHCARDS("Flashcards", Icons.Filled.Style, "drawer_flashcards"),
    QUIZ("Quiz", Icons.Filled.Quiz, "drawer_quiz"),
    STUDENT_PORTAL("Student Portal", Icons.Filled.School, "drawer_student_portal"),
    DIGITAL_ATTENDANCE("Digital Attendance", Icons.Filled.Checklist, "drawer_attendance"),
    ONLINE_CLASSES("Online Classes", Icons.Filled.VideoCall, "drawer_online_classes"),
    DIGITAL_CLASSBOARD("Digital Classboard", Icons.Filled.Brush, "drawer_classboard"),
    DIGITAL_DIARY("Digital Diary", Icons.Filled.EditNote, "drawer_diary"),
    SIMS("Sims", Icons.Filled.Science, "drawer_sims"),
    STUDIO_3D("3D Studio", Icons.Filled.ViewInAr, "drawer_3d_studio"),
    GAMES("Games", Icons.Filled.SportsEsports, "drawer_games"),
    SYLLABUS_SCANNER("Syllabus Scanner", Icons.AutoMirrored.Filled.MenuBook, "drawer_syllabus"),
    NOTES("Notes", Icons.Filled.Description, "drawer_notes")
}

@Composable
fun UltronAiWorkspace(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    currentUserId: String,
    isAdmin: Boolean,
    pendingAdminCount: Int,
    onNotificationsClick: () -> Unit,
    onAdminClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onNavigatePlans: () -> Unit = {},
    onNavigateAwards: () -> Unit = {}
) {
    var activeTool by rememberSaveable { mutableStateOf(AiDrawerTool.CHAT) }
    var prefillChatPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val askUltronFromTool: (String) -> Unit = { prompt ->
        prefillChatPrompt = prompt
        activeTool = AiDrawerTool.CHAT
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ultron_app_icon_1796998600174),
                            contentDescription = "ULTRON logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = "ULTRON Study Suite",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "STUDY · LEARN · GROW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
                    AiDrawerTool.entries.forEach { tool ->
                        NavigationDrawerItem(
                            label = { Text(tool.title) },
                            selected = activeTool == tool,
                            onClick = {
                                activeTool = tool
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(tool.icon, contentDescription = tool.title) },
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag(tool.tag)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            UltronTopBar(
                title = activeTool.title,
                profile = profile,
                isAdmin = isAdmin,
                pendingCount = pendingAdminCount,
                onNotificationsClick = onNotificationsClick,
                onAdminClick = onAdminClick,
                onAvatarClick = onAvatarClick,
                leadingContent = {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("ultron_ai_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Open Ultron AI study menu"
                        )
                    }
                }
            )

            when (activeTool) {
                AiDrawerTool.CHAT -> UltronChatScreen(
                    viewModel = viewModel,
                    profile = profile,
                    currentUserId = currentUserId,
                    prefillPrompt = prefillChatPrompt,
                    onConsumePrefill = { prefillChatPrompt = null },
                    onOpenPlans = onNavigatePlans,
                    onOpenAwards = onNavigateAwards
                )
                AiDrawerTool.FLASHCARDS -> FlashcardsScreen(viewModel = viewModel, profile = profile)
                AiDrawerTool.QUIZ -> QuizScreen(viewModel = viewModel, profile = profile)
                AiDrawerTool.SYLLABUS_SCANNER -> SyllabusScannerScreen(viewModel = viewModel, profile = profile)
                AiDrawerTool.NOTES -> NotesScreen(viewModel = viewModel)
                AiDrawerTool.STUDENT_PORTAL -> StudentPortalScreen(viewModel = viewModel, profile = profile, currentUserId = currentUserId)
                AiDrawerTool.DIGITAL_ATTENDANCE -> DigitalAttendanceScreen(viewModel = viewModel, profile = profile, currentUserId = currentUserId)
                AiDrawerTool.ONLINE_CLASSES -> OnlineClassesScreen(viewModel = viewModel, profile = profile, currentUserId = currentUserId)
                AiDrawerTool.DIGITAL_CLASSBOARD -> DigitalClassboardScreen(
                    viewModel = viewModel,
                    profile = profile,
                    currentUserId = currentUserId,
                    onAskUltron = askUltronFromTool
                )
                AiDrawerTool.DIGITAL_DIARY -> DigitalDiaryScreen(viewModel = viewModel, profile = profile, currentUserId = currentUserId)
                AiDrawerTool.SIMS -> SimsScreen(viewModel = viewModel, profile = profile, onAskUltron = askUltronFromTool)
                AiDrawerTool.STUDIO_3D -> ThreeDStudioScreen(viewModel = viewModel, profile = profile, onAskUltron = askUltronFromTool)
                AiDrawerTool.GAMES -> GamesScreen(viewModel = viewModel, profile = profile)
            }
        }
    }
}
