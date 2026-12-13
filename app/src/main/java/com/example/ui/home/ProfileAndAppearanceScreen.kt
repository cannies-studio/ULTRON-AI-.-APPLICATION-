package com.example.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.ImageUtils
import com.example.core.SUPPORTED_LANGUAGES
import com.example.core.UltronStrings
import com.example.core.YouTubeApiClient
import com.example.data.AiProvider
import com.example.data.CachedAppearance
import com.example.data.ExternalAiProviderClient
import com.example.model.ACCENT_PRESETS
import com.example.model.CardDensity
import com.example.model.FontScaleOption
import com.example.model.ThemeMode
import com.example.model.UserMemory
import com.example.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.formatTokenCount
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.theme.parseHexColor
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndAppearanceScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    appearance: CachedAppearance,
    strings: UltronStrings,
    isAdmin: Boolean,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memories by viewModel.memories.collectAsState()
    val securityState by viewModel.securityState.collectAsState()

    var langExpanded by remember { mutableStateOf(false) }
    var customHexInput by remember(appearance.customAccentHex) { mutableStateOf(appearance.customAccentHex) }

    var editingMemory by remember { mutableStateOf<UserMemory?>(null) }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var memFactInput by remember { mutableStateOf("") }
    var memCategoryInput by remember { mutableStateOf("GOAL") }
    var memImportanceInput by remember { mutableIntStateOf(3) }

    var passcodeInput by remember { mutableStateOf("") }
    var passcodeVerifyMessage by remember { mutableStateOf<String?>(null) }
    var exportedJson by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val updated = appearance.copy(wallpaperId = "custom", customBgUri = uri.toString())
            viewModel.saveAppearance(updated)
            val bmp = ImageUtils.decodeSampledBitmap(context, uri, 960)
            if (bmp != null) {
                scope.launch {
                    val b64 = ImageUtils.compressToBase64(bmp, 220_000)
                    viewModel.ultronRepo.saveUserMedia("WALLPAPER", "Custom Wallpaper", b64)
                }
            }
        }
    }

    val tokensLeft = profile?.tokensRemaining() ?: 0L
    val tokensStr = formatTokenCount(tokensLeft, strings.unlimitedLabel)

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.fullName?.ifBlank { "ULTRON Member" } ?: "ULTRON Member", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${profile?.role ?: "STUDENT"} · ${profile?.schoolName ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Verification: ${profile?.verificationStatus ?: "NOT_SUBMITTED"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        label = "$tokensStr ${if (tokensStr == strings.unlimitedLabel) "" else strings.tokensLeftLabel}",
                        color = Emerald
                    )
                }

                if (isAdmin) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onOpenAdmin,
                        modifier = Modifier.fillMaxWidth().testTag("profile_open_admin_button")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open Admin Command Center")
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                UltronGlassCard {
                    Text("Connected AI & Google Services (Admin Only)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Keys are read securely at build time from AI Studio Secrets via BuildConfig. Google Gemini runs automatically via Firebase AI Logic + App Check.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    val serviceRows = listOf(
                        "Google Gemini (Firebase AI Logic)" to true,
                        "ChatGPT (OPENAI_API_KEY)" to ExternalAiProviderClient.isProviderReady(AiProvider.CHATGPT),
                        "DeepSeek (DEEPSEEK_API_KEY)" to ExternalAiProviderClient.isProviderReady(AiProvider.DEEPSEEK),
                        "Google / YouTube Search (GOOGLE_API_KEY)" to YouTubeApiClient.isConfigured()
                    )
                    serviceRows.forEach { (label, connected) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            StatusPill(
                                label = if (connected) "Ready" else "Set in Secrets",
                                color = if (connected) Emerald else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            UltronGlassCard {
                Text("Language", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = langExpanded,
                    onExpandedChange = { langExpanded = !langExpanded }
                ) {
                    OutlinedTextField(
                        value = profile?.language ?: "English",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Preferred Study Language") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = langExpanded, onDismissRequest = { langExpanded = false }) {
                        SUPPORTED_LANGUAGES.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang) },
                                onClick = {
                                    viewModel.updateLanguage(lang)
                                    langExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            UltronGlassCard(modifier = Modifier.testTag("profile_memories_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Ultron Memories (${memories.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            editingMemory = null
                            memFactInput = ""
                            memCategoryInput = "GOAL"
                            memImportanceInput = 3
                            showMemoryDialog = true
                        },
                        modifier = Modifier.testTag("profile_add_memory_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ultron automatically remembers your class, weak subjects, goals, preferred language, and exam dates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (memories.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "No memories saved yet. Chat with Ultron AI or tap Add to teach Ultron your study preferences.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        memories.take(15).forEach { mem ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${mem.category} · Priority ${mem.importance}/5",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(mem.fact, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = {
                                        editingMemory = mem
                                        memFactInput = mem.fact
                                        memCategoryInput = mem.category
                                        memImportanceInput = mem.importance.toInt().coerceIn(1, 5)
                                        showMemoryDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit memory", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete memory", modifier = Modifier.size(18.dp), tint = CoralError)
                                    }
                                }
                            }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = { viewModel.saveAppearance(CachedAppearance()) },
                        modifier = Modifier.testTag("appearance_reset_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = appearance.themeMode == mode.name,
                            onClick = { viewModel.saveAppearance(appearance.copy(themeMode = mode.name)) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Accent Presets (${ACCENT_PRESETS.size}) + Custom", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                ACCENT_PRESETS.chunked(7).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            Surface(
                                onClick = { viewModel.saveAppearance(appearance.copy(accentPreset = preset.id)) },
                                shape = CircleShape,
                                color = parseHexColor(preset.primaryHex),
                                border = if (appearance.accentPreset == preset.id) {
                                    BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
                                } else null,
                                modifier = Modifier.size(34.dp)
                            ) {}
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customHexInput,
                        onValueChange = { customHexInput = it.take(7) },
                        label = { Text("Custom Accent Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (Regex("^#[0-9A-Fa-f]{6}$").matches(customHexInput.trim())) {
                                viewModel.saveAppearance(
                                    appearance.copy(accentPreset = "custom", customAccentHex = customHexInput.trim())
                                )
                            } else {
                                viewModel.showBanner("Enter a valid 6-digit hex color like #38BDF8")
                            }
                        }
                    ) { Text("Apply") }
                }

                Spacer(Modifier.height(12.dp))
                Text("Background & Built-in Wallpapers", style = MaterialTheme.typography.labelLarge)
                val wallpapers = listOf(
                    "none" to "AMOLED Solid",
                    "gradient_sky" to "Sky Gradient",
                    "aurora" to "Aurora",
                    "orbit" to "Orbit",
                    "prism" to "Prism",
                    "botanical" to "Botanical"
                )
                wallpapers.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (id, label) ->
                            FilterChip(
                                selected = appearance.wallpaperId == id,
                                onClick = { viewModel.saveAppearance(appearance.copy(wallpaperId = id)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload Own Background Image")
                }

                Spacer(Modifier.height(8.dp))
                Text("Background Blur: ${(appearance.bgBlur * 24).toInt()} px", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = appearance.bgBlur,
                    onValueChange = { viewModel.saveAppearance(appearance.copy(bgBlur = it), syncCloud = false) },
                    onValueChangeFinished = { viewModel.saveAppearance(appearance, syncCloud = true) }
                )
                Text("Readability Dim Overlay: ${(appearance.bgDim * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = appearance.bgDim,
                    valueRange = 0.15f..0.85f,
                    onValueChange = { viewModel.saveAppearance(appearance.copy(bgDim = it), syncCloud = false) },
                    onValueChangeFinished = { viewModel.saveAppearance(appearance, syncCloud = true) }
                )

                Spacer(Modifier.height(8.dp))
                Text("Font Size & Card Density", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontScaleOption.entries.forEach { f ->
                        FilterChip(
                            selected = appearance.fontScale == f.name,
                            onClick = { viewModel.saveAppearance(appearance.copy(fontScale = f.name)) },
                            label = { Text(f.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardDensity.entries.forEach { d ->
                        FilterChip(
                            selected = appearance.cardDensity == d.name,
                            onClick = { viewModel.saveAppearance(appearance.copy(cardDensity = d.name)) },
                            label = { Text(d.label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Home Dashboard Widgets", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show UP & Streak Widget", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = appearance.showStreakWidget,
                        onCheckedChange = { viewModel.saveAppearance(appearance.copy(showStreakWidget = it)) }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Today's Tasks Widget", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = appearance.showTasksWidget,
                        onCheckedChange = { viewModel.saveAppearance(appearance.copy(showTasksWidget = it)) }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Active Classes Widget", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = appearance.showClassesWidget,
                        onCheckedChange = { viewModel.saveAppearance(appearance.copy(showClassesWidget = it)) }
                    )
                }
            }
        }

        item {
            UltronGlassCard(modifier = Modifier.testTag("profile_privacy_card")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Privacy, Security & Data", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (securityState.hasPassword) "PBKDF2 local study lock is active."
                    else "Set a local PBKDF2 study passcode (locks for 5m after 5 failed attempts).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = { passcodeInput = it },
                    label = { Text("Study Passcode (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("profile_passcode_input")
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.setLocalPassword(passcodeInput)
                            passcodeInput = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Passcode")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.verifyLocalPassword(passcodeInput) { _, msg ->
                                passcodeVerifyMessage = msg
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Verify")
                    }
                }
                if (!passcodeVerifyMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        passcodeVerifyMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (passcodeVerifyMessage!!.contains("verified", ignoreCase = true)) Emerald else AmberWarning
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.exportMyDataJson { res ->
                            res.onSuccess { exportedJson = it }
                                .onFailure { viewModel.showBanner(it.localizedMessage ?: "Export failed") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("profile_export_data_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export My Data (JSON)")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("profile_delete_account_button")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete My Account & Data")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showMemoryDialog) {
        AlertDialog(
            onDismissRequest = { showMemoryDialog = false },
            title = { Text(if (editingMemory == null) "Add Ultron Memory" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = memFactInput,
                        onValueChange = { memFactInput = it },
                        label = { Text("What should Ultron remember?") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CLASS", "WEAK_SUBJECT", "GOAL", "LANGUAGE", "EXAM_DATE", "GENERAL").forEach { cat ->
                            FilterChip(
                                selected = memCategoryInput == cat,
                                onClick = { memCategoryInput = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Text("Importance: $memImportanceInput / 5", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = memImportanceInput.toFloat(),
                        onValueChange = { memImportanceInput = it.toInt().coerceIn(1, 5) },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (memFactInput.isNotBlank()) {
                        viewModel.saveMemory(
                            memoryId = editingMemory?.id,
                            fact = memFactInput.trim(),
                            category = memCategoryInput,
                            importance = memImportanceInput.toLong()
                        )
                        showMemoryDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showMemoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    exportedJson?.let { jsonStr ->
        AlertDialog(
            onDismissRequest = { exportedJson = null },
            title = { Text("Your ULTRON Data Export (JSON)") },
            text = {
                Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(jsonStr, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("ULTRON Export", jsonStr))
                    viewModel.showBanner("Export JSON copied to clipboard.")
                    exportedJson = null
                }) { Text("Copy JSON") }
            },
            dismissButton = {
                TextButton(onClick = { exportedJson = null }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteConfirm = false },
            title = { Text("Delete Account & Data?") },
            text = {
                Text("This permanently erases your profile, AI conversations, memories, reports, tasks, notes, quizzes, flashcards, and progress from this app.")
            },
            confirmButton = {
                Button(
                    enabled = !deletingAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralError),
                    onClick = {
                        deletingAccount = true
                        viewModel.deleteMyAccountData { res ->
                            deletingAccount = false
                            res.onSuccess {
                                showDeleteConfirm = false
                                onSignOut()
                            }.onFailure { err ->
                                showDeleteConfirm = false
                                viewModel.showBanner(err.localizedMessage ?: "Failed to delete account data.")
                            }
                        }
                    }
                ) { Text(if (deletingAccount) "Deleting..." else "Delete Permanently") }
            },
            dismissButton = {
                TextButton(enabled = !deletingAccount, onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
