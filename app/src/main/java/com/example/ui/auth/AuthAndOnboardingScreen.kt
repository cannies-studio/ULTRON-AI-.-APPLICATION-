package com.example.ui.auth

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.ImageUtils
import com.example.core.SUPPORTED_LANGUAGES
import com.example.core.UltronI18n
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.data.IdOcrResult
import com.example.model.UserRole
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.theme.UltronBackdrop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period

@Composable
fun AuthScreen(
    onAuthenticated: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedRole by rememberSaveable { mutableStateOf(UserRole.STUDENT.name) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthenticated(selectedRole) },
            onUnauthenticated = {},
            scope = scope
        )
    }

    UltronBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ultron_app_icon_1796998600174),
                        contentDescription = "ULTRON logo",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Text(
                    text = "ULTRON",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Study smarter. Go further.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "CANNIES STUDIO · Multi-School Adaptive Learning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step 1 of 5",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "20%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { 0.2f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Choose your role & sign in",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Returning users sign in directly with Google on Step 1 to reach their saved account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    RoleSelectionGrid(
                        selectedRole = selectedRole,
                        onSelectRole = { selectedRole = it }
                    )

                    Spacer(Modifier.height(16.dp))

                    if (!errorText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CoralError.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorText.orEmpty(),
                                color = CoralError,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Button(
                        onClick = {
                            isLoading = true
                            errorText = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthenticated(selectedRole)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorText = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Signing in...")
                        } else {
                            Text("Sign in with Google")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleSelectionGrid(
    selectedRole: String,
    onSelectRole: (String) -> Unit
) {
    val roles = listOf(
        Triple(UserRole.STUDENT, "Courses, Ultron AI, Focus, Awards", Icons.Filled.School),
        Triple(UserRole.PARENT, "Sign diary, monitor child progress", Icons.Filled.FamilyRestroom),
        Triple(UserRole.TEACHER, "Classes, attendance, assignments", Icons.Filled.Badge),
        Triple(UserRole.PRINCIPAL, "School-wide oversight & approvals", Icons.Filled.VerifiedUser)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        roles.forEach { (role, subtitle, icon) ->
            val selected = selectedRole == role.name
            Surface(
                onClick = { onSelectRole(role.name) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("role_option_${role.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = role.label,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingWizardScreen(
    initialEmail: String,
    initialDisplayName: String,
    initialRole: String = UserRole.STUDENT.name,
    initialStep: Int = 1,
    onScanId: suspend (Bitmap, String, String, String) -> Result<IdOcrResult>,
    onComplete: (
        fullName: String,
        nickname: String,
        role: String,
        schoolName: String,
        schoolCity: String,
        className: String,
        section: String,
        rollNumber: String,
        dateOfBirth: String,
        age: Long,
        guardianConsent: Boolean,
        guardianEmail: String,
        contactEmail: String,
        language: String,
        idCardBitmap: Bitmap?,
        ocrResult: IdOcrResult?,
        skippedTeacherId: Boolean,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onSaveLocalPassword: (String) -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(initialStep.coerceIn(1, 5)) }
    var selectedRole by rememberSaveable {
        mutableStateOf(
            if (initialRole in UserRole.entries.map { it.name }) initialRole else UserRole.STUDENT.name
        )
    }
    var fullName by rememberSaveable { mutableStateOf(initialDisplayName) }
    var nickname by rememberSaveable {
        mutableStateOf(initialDisplayName.substringBefore(" ").ifBlank { "" })
    }
    var schoolName by rememberSaveable { mutableStateOf("") }
    var schoolCity by rememberSaveable { mutableStateOf("") }
    var className by rememberSaveable { mutableStateOf("10") }
    var section by rememberSaveable { mutableStateOf("A") }
    var rollNumber by rememberSaveable { mutableStateOf("") }
    var dobText by rememberSaveable { mutableStateOf("2010-05-15") }
    var contactEmail by rememberSaveable { mutableStateOf(initialEmail) }
    var accountPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var guardianConsent by rememberSaveable { mutableStateOf(false) }
    var guardianEmail by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf("English") }
    var langExpanded by remember { mutableStateOf(false) }

    var idCardBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ocrResult by remember { mutableStateOf<IdOcrResult?>(null) }
    var isScanningId by remember { mutableStateOf(false) }
    var skippedTeacherId by rememberSaveable { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val calculatedAge = remember(dobText) { computeAgeFromIso(dobText) }
    val strings = remember(language) { UltronI18n.forLanguage(language) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = ImageUtils.decodeSampledBitmap(context, uri, 1024)
            if (bmp != null) {
                idCardBitmap = bmp
                skippedTeacherId = false
                ocrResult = null
                isScanningId = true
                scope.launch {
                    val res = onScanId(bmp, fullName, schoolName, rollNumber)
                    isScanningId = false
                    res.onSuccess { ocr ->
                        ocrResult = ocr
                        if (ocr.isAadhaarDetected) {
                            validationError = "Aadhaar cards are never accepted. Please upload a valid school/institution ID card."
                        } else {
                            validationError = null
                        }
                    }.onFailure { err ->
                        validationError = "OCR notice: ${err.localizedMessage}. You can still submit for manual Admin review."
                    }
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            idCardBitmap = bmp
            skippedTeacherId = false
            ocrResult = null
            isScanningId = true
            scope.launch {
                val res = onScanId(bmp, fullName, schoolName, rollNumber)
                isScanningId = false
                res.onSuccess { ocr ->
                    ocrResult = ocr
                    if (ocr.isAadhaarDetected) {
                        validationError = "Aadhaar cards are never accepted. Please retake with a school/institution ID card."
                    } else {
                        validationError = null
                    }
                }.onFailure { err ->
                    validationError = "OCR notice: ${err.localizedMessage}. You can still submit for manual Admin review."
                }
            }
        }
    }

    UltronBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 1) {
                        IconButton(
                            onClick = {
                                validationError = null
                                step -= 1
                            },
                            modifier = Modifier.testTag("onboarding_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                    Text(
                        text = "${strings.stepLabel} $step of 5",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onSignOut) {
                        Text("Switch Account")
                    }
                }

                val pct = step * 20
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Account Setup",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { step / 5f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(16.dp))

                AnimatedContent(targetState = step, label = "onboarding_step") { currentStep ->
                    UltronGlassCard {
                        when (currentStep) {
                            1 -> {
                                Text("Confirm your role", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Admin roles cannot be selected and are verified exclusively by the backend.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                RoleSelectionGrid(
                                    selectedRole = selectedRole,
                                    onSelectRole = { selectedRole = it }
                                )
                            }

                            2 -> {
                                Text("Tell us your name", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_fullname_input")
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = nickname,
                                    onValueChange = { nickname = it },
                                    label = { Text("Nickname") },
                                    placeholder = { Text("e.g., Ashok") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_nickname_input")
                                )
                            }

                            3 -> {
                                Text("School & profile details", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = schoolName,
                                    onValueChange = { schoolName = it },
                                    label = { Text("School / Institution Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_school_input")
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = schoolCity,
                                    onValueChange = { schoolCity = it },
                                    label = { Text("City / Campus") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = className,
                                        onValueChange = { className = it },
                                        label = {
                                            Text(
                                                when (selectedRole) {
                                                    UserRole.PARENT.name -> "Child's Class"
                                                    UserRole.TEACHER.name -> "Class / Dept"
                                                    else -> "Class"
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("onboarding_class_input")
                                    )
                                    OutlinedTextField(
                                        value = section,
                                        onValueChange = { section = it },
                                        label = { Text("Section") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("onboarding_section_input")
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = rollNumber,
                                    onValueChange = { rollNumber = it },
                                    label = { Text("Roll Number / Staff ID (e.g. 12A)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_roll_input")
                                )

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = dobText,
                                        onValueChange = { dobText = it },
                                        label = { Text("Date of Birth (YYYY-MM-DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("onboarding_dob_input")
                                    )
                                    StatusPill(
                                        label = "Age: $calculatedAge",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = { Text("Email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_email_input")
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = accountPassword,
                                    onValueChange = { accountPassword = it },
                                    label = { Text("Account Password (Min 6 chars)") },
                                    singleLine = true,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showPassword) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_password_input")
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Password is validated locally and never stored in plain text in cloud records.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(Modifier.height(10.dp))
                                ExposedDropdownMenuBox(
                                    expanded = langExpanded,
                                    onExpandedChange = { langExpanded = !langExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = language,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("App & Ultron Language") },
                                        leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langExpanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = langExpanded,
                                        onDismissRequest = { langExpanded = false }
                                    ) {
                                        SUPPORTED_LANGUAGES.forEach { lang ->
                                            DropdownMenuItem(
                                                text = { Text(lang) },
                                                onClick = {
                                                    language = lang
                                                    langExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                if (calculatedAge < 18L) {
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                "Under-18 Guardian Consent (DPDP Safeguard)",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            OutlinedTextField(
                                                value = guardianEmail,
                                                onValueChange = { guardianEmail = it },
                                                label = { Text("Parent / Guardian Email") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(
                                                    checked = guardianConsent,
                                                    onCheckedChange = { guardianConsent = it },
                                                    modifier = Modifier.testTag("onboarding_guardian_checkbox")
                                                )
                                                Text(
                                                    "Parent or guardian approves creating this student study account.",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            4 -> {
                                when (selectedRole) {
                                    UserRole.PRINCIPAL.name, UserRole.PARENT.name -> {
                                        Text(
                                            text = if (selectedRole == UserRole.PRINCIPAL.name)
                                                "Principal Verification" else "Parent Profile Ready",
                                            style = MaterialTheme.typography.headlineSmall
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = if (selectedRole == UserRole.PRINCIPAL.name)
                                                "Principals are not asked for an ID card. Your school portal request will be queued for Admin approval while personal study tools remain available."
                                            else
                                                "Parents are not asked for an ID card. You can link to your child's digital diary inside the Student Portal.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    else -> {
                                        val isTeacher = selectedRole == UserRole.TEACHER.name
                                        Text(
                                            text = if (isTeacher) "Teacher ID Verification (Optional)"
                                            else "School ID Card Verification",
                                            style = MaterialTheme.typography.headlineSmall
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Upload your school or institution ID card (never Aadhaar). Gemini Vision checks your name, school, and ID number before Admin/Principal review.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(12.dp))

                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    photoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("id_gallery_button")
                                            ) {
                                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Gallery")
                                            }
                                            OutlinedButton(
                                                onClick = { cameraLauncher.launch(null) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("id_camera_button")
                                            ) {
                                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Camera")
                                            }
                                        }

                                        if (idCardBitmap != null) {
                                            Spacer(Modifier.height(12.dp))
                                            Image(
                                                bitmap = idCardBitmap!!.asImageBitmap(),
                                                contentDescription = "ID card preview",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(180.dp)
                                                    .clip(RoundedCornerShape(14.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        }

                                        if (isScanningId) {
                                            Spacer(Modifier.height(12.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Text("Scanning ID with Gemini Vision...", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }

                                        ocrResult?.let { ocr ->
                                            Spacer(Modifier.height(12.dp))
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (ocr.isAadhaarDetected) CoralError.copy(alpha = 0.14f)
                                                else Emerald.copy(alpha = 0.14f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text(
                                                        text = if (ocr.isAadhaarDetected) "Aadhaar Rejected" else "Vision Scan Result",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (ocr.isAadhaarDetected) CoralError else Emerald
                                                    )
                                                    Text("Detected Name: ${ocr.extractedName.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                                    Text("Detected School: ${ocr.extractedSchool.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                                    Text("Detected ID: ${ocr.extractedIdNumber.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                                    if (ocr.matchSummary.isNotBlank()) {
                                                        Text(ocr.matchSummary, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                            }
                                        }

                                        if (isTeacher) {
                                            Spacer(Modifier.height(12.dp))
                                            TextButton(
                                                onClick = {
                                                    skippedTeacherId = true
                                                    idCardBitmap = null
                                                    ocrResult = null
                                                    validationError = null
                                                    step = 5
                                                },
                                                modifier = Modifier.testTag("teacher_skip_id_button")
                                            ) {
                                                Text("Skip ID for now (sends verification notice to Admins)")
                                            }
                                        }
                                    }
                                }
                            }

                            5 -> {
                                Text("ULTRON Features & Precautions", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Key Features",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                PrecautionRow(
                                    Icons.Filled.AutoAwesome,
                                    "Ultron AI Tutor & Image Generation",
                                    "Multi-provider chat, quizzes, flashcards, syllabus roadmaps, and educational images in one workspace."
                                )
                                PrecautionRow(
                                    Icons.Filled.Timer,
                                    "Focus Timer, Tasks & Awards",
                                    "AI study schedule blocks, Ultron Points (UP), streak rewards, and school opt-in leaderboards."
                                )
                                PrecautionRow(
                                    Icons.Filled.Science,
                                    "Sims, 3D Studio, Games & Portal",
                                    "Interactive science labs, saved 3D/game high scores, and Google Classroom-style school classes."
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Safety Precautions",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberWarning
                                )
                                Spacer(Modifier.height(4.dp))
                                PrecautionRow(
                                    Icons.Filled.Security,
                                    "Strict Privacy & School Isolation",
                                    "School ID cards are readable only by you and verified Admins. Aadhaar uploads are always blocked."
                                )
                                PrecautionRow(
                                    Icons.Filled.VerifiedUser,
                                    "Human-Gated School Access",
                                    "Personal Ultron AI, Focus, Tasks, Flashcards & Quizzes work right away; school tools unlock upon approval."
                                )
                                PrecautionRow(
                                    Icons.Filled.Warning,
                                    "Zero-Token Safety on Failures",
                                    "You are charged tokens only after successful AI responses. Failed calls cost nothing."
                                )
                            }
                        }

                        if (!validationError.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = validationError.orEmpty(),
                                color = CoralError,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                validationError = null
                                when (step) {
                                    1 -> step = 2
                                    2 -> {
                                        if (fullName.trim().length < 2) {
                                            validationError = "Please enter your full name."
                                        } else {
                                            if (nickname.isBlank()) nickname = fullName.trim().substringBefore(" ")
                                            step = 3
                                        }
                                    }
                                    3 -> {
                                        when {
                                            schoolName.trim().length < 2 -> validationError = "Please enter your school name."
                                            !contactEmail.contains("@") -> validationError = "Please enter a valid email address."
                                            accountPassword.trim().length < 6 -> validationError = "Please create a password (at least 6 characters)."
                                            calculatedAge < 18L && !guardianConsent -> validationError = "Under-18 accounts require guardian consent."
                                            else -> {
                                                onSaveLocalPassword(accountPassword)
                                                step = 4
                                            }
                                        }
                                    }
                                    4 -> {
                                        val requiresId = selectedRole == UserRole.STUDENT.name
                                        when {
                                            requiresId && idCardBitmap == null ->
                                                validationError = "Students must upload a school ID card to continue."
                                            ocrResult?.isAadhaarDetected == true ->
                                                validationError = "Aadhaar cannot be uploaded. Please select a school ID card."
                                            else -> step = 5
                                        }
                                    }
                                    5 -> {
                                        isSubmitting = true
                                        onComplete(
                                            fullName,
                                            nickname,
                                            selectedRole,
                                            schoolName,
                                            schoolCity,
                                            className,
                                            section,
                                            rollNumber,
                                            dobText,
                                            calculatedAge,
                                            guardianConsent || calculatedAge >= 18L,
                                            guardianEmail,
                                            contactEmail,
                                            language,
                                            idCardBitmap,
                                            ocrResult,
                                            skippedTeacherId
                                        ) { res ->
                                            isSubmitting = false
                                            res.onFailure { err ->
                                                validationError = err.localizedMessage ?: "Failed to save onboarding."
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isSubmitting && !isScanningId,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("onboarding_next_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (step == 5) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Setting up account...")
                            } else {
                                Text(if (step == 5) strings.enterUltron else "Continue")
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrecautionRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun computeAgeFromIso(dob: String): Long {
    return try {
        val birth = LocalDate.parse(dob.trim())
        val years = Period.between(birth, LocalDate.now()).years.toLong()
        years.coerceIn(4L, 100L)
    } catch (_: Exception) {
        16L
    }
}
