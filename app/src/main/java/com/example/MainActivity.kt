package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.UltronI18n
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.AppearanceStore
import com.example.data.StudyAndPortalRepository
import com.example.data.UltronAiRepository
import com.example.data.UltronRepository
import com.example.ui.ai.UltronAiWorkspace
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingWizardScreen
import com.example.ui.components.MainTab
import com.example.ui.components.UltronBottomBar
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.UltronNavigationRail
import com.example.ui.components.UltronTopBar
import com.example.ui.focus.FocusScreen
import com.example.ui.focus.TasksScreen
import com.example.ui.home.AdminDashboardScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.ProfileAndAppearanceScreen
import com.example.ui.rewards.AwardsScreen
import com.example.ui.rewards.PlansScreen
import com.example.ui.theme.UltronBackdrop
import com.example.ui.theme.UltronTheme
import com.example.ui.viewmodel.ProfileUiState
import com.example.ui.viewmodel.UltronAppViewModel
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        configureAppCheck(this, intent)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltronRootApp()
        }
    }
}

@Composable
fun UltronRootApp() {
    val authUser by remember { Firebase.auth.authStateFlow() }.collectAsState(initial = Firebase.auth.currentUser)
    var selectedOnboardingRole by rememberSaveable { mutableStateOf(UserRole.STUDENT.name) }
    var fromStepOneAuth by rememberSaveable { mutableStateOf(false) }

    val user = authUser
    if (user == null) {
        UltronTheme {
            AuthScreen(
                onAuthenticated = { chosenRole ->
                    selectedOnboardingRole = chosenRole
                    fromStepOneAuth = true
                }
            )
        }
        return
    }

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    key(user.uid) {
        val viewModel: UltronAppViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val dbName = context.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbName)
                    val ultronRepo = UltronRepository(db)
                    val studyRepo = StudyAndPortalRepository(db)
                    val aiRepo = UltronAiRepository()
                    val appearanceStore = AppearanceStore(context.applicationContext)
                    UltronAppViewModel(
                        currentUserId = user.uid,
                        ultronRepo = ultronRepo,
                        studyRepo = studyRepo,
                        aiRepo = aiRepo,
                        appearanceStore = appearanceStore
                    )
                }
            }
        )

        val appearance by viewModel.cachedAppearance.collectAsState()
        val profileState by viewModel.profileState.collectAsState()
        val platformConfig by viewModel.platformConfig.collectAsState()
        val statusBanner by viewModel.statusBanner.collectAsState()
        val isAdminVerified by viewModel.isAdminFlow.collectAsState()
        val adminNotices by viewModel.adminNotices.collectAsState()
        val adminVerifications by viewModel.adminVerificationRequests.collectAsState()
        val adminPayments by viewModel.adminPaymentRequests.collectAsState()

        val performSignOut: () -> Unit = {
            fromStepOneAuth = false
            scope.launch {
                signOutUser(credentialManager, scope)
            }
        }

        UltronTheme(appearance = appearance) {
            when (val pState = profileState) {
                ProfileUiState.Loading -> {
                    UltronBackdrop {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is ProfileUiState.Error -> {
                    UltronBackdrop {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UltronGlassCard {
                                Text("Account Load Notice", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(6.dp))
                                Text(pState.message, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = performSignOut) { Text("Sign Out & Retry") }
                            }
                        }
                    }
                }

                is ProfileUiState.Ready -> {
                    val profile = pState.profile
                    if (profile == null || !profile.onboardingCompleted) {
                        OnboardingWizardScreen(
                            initialEmail = user.email.orEmpty(),
                            initialDisplayName = user.displayName.orEmpty(),
                            initialRole = selectedOnboardingRole,
                            initialStep = if (fromStepOneAuth) 2 else 1,
                            onScanId = { bmp, name, school, idNum ->
                                viewModel.scanIdWithGemini(bmp, name, school, idNum)
                            },
                            onComplete = { fullName, nickname, role, schoolName, schoolCity,
                                           className, section, rollNum, dob, age, consent,
                                           guardianEmail, contactEmail, lang, idBmp, ocr, skippedTeacher, onDone ->
                                viewModel.submitOnboarding(
                                    fullName, nickname, role, schoolName, schoolCity,
                                    className, section, rollNum, dob, age, consent,
                                    guardianEmail, contactEmail, lang, idBmp, ocr, skippedTeacher, onDone
                                )
                            },
                            onSaveLocalPassword = { pwd -> viewModel.setLocalPassword(pwd) },
                            onSignOut = performSignOut
                        )
                    } else {
                        UltronMainScaffold(
                            viewModel = viewModel,
                            profile = profile,
                            currentUserId = user.uid,
                            appearance = appearance,
                            platformConfig = platformConfig,
                            isAdmin = isAdminVerified,
                            pendingAdminCount = if (isAdminVerified) {
                                adminNotices.count { !it.resolved } +
                                    adminVerifications.count { it.status == "PENDING_REVIEW" } +
                                    adminPayments.count { it.status == "PENDING" }
                            } else 0,
                            statusBanner = statusBanner,
                            onSignOut = performSignOut
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UltronMainScaffold(
    viewModel: UltronAppViewModel,
    profile: com.example.model.UserProfile,
    currentUserId: String,
    appearance: com.example.data.CachedAppearance,
    platformConfig: com.example.model.PlatformConfig,
    isAdmin: Boolean,
    pendingAdminCount: Int,
    statusBanner: String?,
    onSignOut: () -> Unit
) {
    val strings = remember(profile.language) { UltronI18n.forLanguage(profile.language) }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var showAdminScreen by rememberSaveable { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner)
            viewModel.clearBanner()
        }
    }

    if (showAdminScreen && isAdmin) {
        UltronBackdrop {
            AdminDashboardScreen(
                viewModel = viewModel,
                config = platformConfig,
                onBack = { showAdminScreen = false }
            )
        }
        return
    }

    val notices by viewModel.adminNotices.collectAsState()
    val payments by viewModel.myPayments.collectAsState()

    UltronBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        UltronBottomBar(
                            currentTab = currentTab,
                            strings = strings,
                            onSelect = { currentTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        UltronNavigationRail(
                            currentTab = currentTab,
                            strings = strings,
                            onSelect = { currentTab = it }
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (currentTab != MainTab.ULTRON_AI) {
                            UltronTopBar(
                                title = currentTab.label(strings),
                                profile = profile,
                                isAdmin = isAdmin,
                                pendingCount = pendingAdminCount,
                                onNotificationsClick = { showNotifications = true },
                                onAdminClick = { showAdminScreen = true },
                                onAvatarClick = { currentTab = MainTab.PROFILE }
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    profile = profile,
                                    appearance = appearance,
                                    strings = strings,
                                    onNavigateTab = { currentTab = it }
                                )
                                MainTab.ULTRON_AI -> UltronAiWorkspace(
                                    viewModel = viewModel,
                                    profile = profile,
                                    currentUserId = currentUserId,
                                    isAdmin = isAdmin,
                                    pendingAdminCount = pendingAdminCount,
                                    onNotificationsClick = { showNotifications = true },
                                    onAdminClick = { showAdminScreen = true },
                                    onAvatarClick = { currentTab = MainTab.PROFILE },
                                    onNavigatePlans = { currentTab = MainTab.PLANS },
                                    onNavigateAwards = { currentTab = MainTab.AWARDS }
                                )
                                MainTab.FOCUS -> FocusScreen(
                                    viewModel = viewModel,
                                    profile = profile,
                                    config = platformConfig
                                )
                                MainTab.TASKS -> TasksScreen(viewModel = viewModel)
                                MainTab.AWARDS -> AwardsScreen(viewModel = viewModel, profile = profile)
                                MainTab.PLANS -> PlansScreen(
                                    viewModel = viewModel,
                                    profile = profile,
                                    config = platformConfig,
                                    strings = strings
                                )
                                MainTab.PROFILE -> ProfileAndAppearanceScreen(
                                    viewModel = viewModel,
                                    profile = profile,
                                    appearance = appearance,
                                    strings = strings,
                                    isAdmin = isAdmin,
                                    onOpenAdmin = { showAdminScreen = true },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showNotifications) {
            ModalBottomSheet(onDismissRequest = { showNotifications = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp)
                ) {
                    Text("Notifications", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Text("Verification: ${profile.verificationStatus}", style = MaterialTheme.typography.bodyMedium)
                    if (payments.isNotEmpty()) {
                        Text(
                            "Latest payment (${payments.first().plan}): ${payments.first().status}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (isAdmin && notices.any { !it.resolved }) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Admin Queue: ${notices.count { !it.resolved }} unresolved notices.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
