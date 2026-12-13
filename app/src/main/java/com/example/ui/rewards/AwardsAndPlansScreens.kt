package com.example.ui.rewards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import com.example.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ImageUtils
import com.example.core.UltronStrings
import com.example.model.PlanTier
import com.example.model.PlatformConfig
import com.example.model.ULTRON_BADGES
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.formatTokenCount
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch

@Composable
fun AwardsScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?
) {
    val leaderboard by viewModel.leaderboard.collectAsState()
    val scope = rememberCoroutineScope()

    val ultronPoints = profile?.ultronPoints ?: 0L
    val level = profile?.level() ?: 1
    val upIntoLevel = UltronPointsPolicy.progressIntoLevel(ultronPoints)
    val earnedBadges = profile?.badges ?: emptyList()

    var nicknameInput by remember(profile?.nickname) {
        mutableStateOf(profile?.nickname?.ifBlank { profile.fullName }.orEmpty())
    }
    var optIn by remember(profile?.leaderboardOptIn) {
        mutableStateOf(profile?.leaderboardOptIn ?: false)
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
                        Text("Level $level Scholar", style = MaterialTheme.typography.headlineSmall)
                        Text("$ultronPoints UP (Ultron Points)", style = MaterialTheme.typography.bodyMedium)
                    }
                    StatusPill(
                        label = "${profile?.streakDays ?: 0L}d Streak",
                        color = AmberWarning
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { upIntoLevel },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${ultronPoints % 50}/50 UP to Level ${level + 1}", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Best: ${profile?.longestStreak ?: 0L} days", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Text("Badges (${earnedBadges.size} / ${ULTRON_BADGES.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(ULTRON_BADGES, key = { it.id }) { badge ->
            val unlocked = badge.id in earnedBadges
            UltronGlassCard(
                border = BorderStroke(
                    1.dp,
                    if (unlocked) Emerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (unlocked) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(badge.title, style = MaterialTheme.typography.titleSmall)
                        Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (unlocked) {
                        StatusPill(label = "Unlocked", color = Emerald)
                    }
                }
            }
        }

        item {
            UltronGlassCard {
                Text("School Opt-In Leaderboard", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Only nicknames are shared inside ${profile?.schoolName?.ifBlank { "your school" }}. Your real name, email, and phone remain private.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { nicknameInput = it },
                    label = { Text("Public Study Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Participate in School Leaderboard", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = optIn,
                        onCheckedChange = { next ->
                            optIn = next
                            scope.launch {
                                viewModel.studyRepo.updateLeaderboardOptIn(
                                    schoolId = profile?.schoolId ?: "pending_school",
                                    className = profile?.className.orEmpty(),
                                    nickname = nicknameInput.ifBlank { profile?.nickname ?: "Learner" },
                                    xp = profile?.ultronPoints ?: 0L,
                                    streakDays = profile?.streakDays ?: 0L,
                                    optIn = next
                                )
                            }
                        },
                        modifier = Modifier.testTag("leaderboard_optin_switch")
                    )
                }
                if (leaderboard.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    leaderboard.take(15).forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("#${idx + 1}  ${entry.nickname}", style = MaterialTheme.typography.bodyMedium)
                            Text("${entry.xp} UP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun PlansScreen(
    viewModel: UltronAppViewModel,
    profile: UserProfile?,
    config: PlatformConfig,
    strings: UltronStrings
) {
    val context = LocalContext.current
    val payments by viewModel.myPayments.collectAsState()
    val planDefs by viewModel.plans.collectAsState()
    val scope = rememberCoroutineScope()

    val basicPlanDef = planDefs.firstOrNull { it.name == "BASIC" }
    val proPlanDef = planDefs.firstOrNull { it.name == "PRO" }
    val freePlanDef = planDefs.firstOrNull { it.name == "FREE" }

    val basicFirst = basicPlanDef?.firstMonthInr ?: config.basicFirstPrice
    val basicMonthly = basicPlanDef?.monthlyInr ?: config.basicMonthlyPrice
    val proFirst = proPlanDef?.firstMonthInr ?: config.proFirstPrice
    val proMonthly = proPlanDef?.monthlyInr ?: config.proMonthlyPrice

    var selectedPlan by remember { mutableStateOf("BASIC") }
    var isFirstMonthPromo by remember { mutableStateOf(true) }
    var utrInput by remember { mutableStateOf("") }
    var screenshotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var showQrZoom by remember { mutableStateOf(false) }

    val selectedAmount = when (selectedPlan) {
        "PRO" -> if (isFirstMonthPromo) proFirst else proMonthly
        else -> if (isFirstMonthPromo) basicFirst else basicMonthly
    }
    val userUp = profile?.ultronPoints ?: 0L

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            screenshotBitmap = ImageUtils.decodeSampledBitmap(context, uri, 960)
        }
    }

    val tokensLeft = profile?.tokensRemaining() ?: 0L
    val tokensDisplay = formatTokenCount(tokensLeft, strings.unlimitedLabel)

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
                        Text("Current Plan: ${profile?.plan ?: "FREE"}", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "$tokensDisplay ${if (tokensDisplay == strings.unlimitedLabel) "" else strings.tokensLeftLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("plans_tokens_left_text")
                        )
                    }
                    Icon(
                        Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        item {
            PlanTierCard(
                name = PlanTier.FREE.name,
                price = "₹0 / month",
                tokensInfo = "${formatTokenCount(freePlanDef?.monthlyTokenLimit ?: config.freeTokens, strings.unlimitedLabel)} tokens/month",
                highlights = listOf(
                    freePlanDef?.description?.ifBlank { null } ?: "2 Daily Focus sessions",
                    "10M tokens/month",
                    "Ultron AI, Quiz, Flashcards, Tasks"
                ),
                isCurrent = profile?.plan == "FREE",
                selected = false,
                onSelect = {}
            )
        }

        item {
            PlanTierCard(
                name = PlanTier.BASIC.name,
                price = "₹$basicFirst 1st mo · ₹$basicMonthly/mo · ${UltronPointsPolicy.BASIC_REDEEM_UP_COST} UP",
                tokensInfo = "${formatTokenCount(basicPlanDef?.monthlyTokenLimit ?: config.basicTokens, strings.unlimitedLabel)} tokens/month",
                highlights = listOf(
                    basicPlanDef?.description?.ifBlank { null } ?: "Up to 5 Daily Focus in Exam Mode",
                    "1B tokens/month",
                    "Full Homework Helper & Diagrams"
                ),
                isCurrent = profile?.plan == "BASIC",
                selected = selectedPlan == "BASIC",
                onSelect = { selectedPlan = "BASIC" }
            )
        }

        item {
            PlanTierCard(
                name = PlanTier.PRO.name,
                price = "₹$proFirst 1st mo · ₹$proMonthly/mo · ${UltronPointsPolicy.PRO_REDEEM_UP_COST} UP",
                tokensInfo = "${strings.unlimitedLabel} tokens",
                highlights = listOf(
                    proPlanDef?.description?.ifBlank { null } ?: "Up to 10 Daily Focus in Exam Mode",
                    "Unlimited tokens",
                    "Priority AI Routing & Image Generation"
                ),
                isCurrent = profile?.plan == "PRO",
                selected = selectedPlan == "PRO",
                onSelect = { selectedPlan = "PRO" }
            )
        }

        item {
            UltronGlassCard(modifier = Modifier.testTag("plans_redeem_up_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Redeem Ultron Points (UP)", style = MaterialTheme.typography.titleMedium)
                    StatusPill(label = "$userUp UP available", color = Emerald)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Earn UP daily from Tasks (+${UltronPointsPolicy.TASK_UP}), Focus (+${UltronPointsPolicy.FOCUS_UP}), Quizzes (+${UltronPointsPolicy.QUIZ_UP}), Flashcards, Sims & Games. Redeem 350 UP for 1 month BASIC or 600 UP for 1 month PRO.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.redeemPlanWithUp("BASIC") },
                        enabled = userUp >= UltronPointsPolicy.BASIC_REDEEM_UP_COST,
                        modifier = Modifier.weight(1f).testTag("redeem_basic_up_button")
                    ) {
                        Text("Basic (${UltronPointsPolicy.BASIC_REDEEM_UP_COST} UP)")
                    }
                    Button(
                        onClick = { viewModel.redeemPlanWithUp("PRO") },
                        enabled = userUp >= UltronPointsPolicy.PRO_REDEEM_UP_COST,
                        modifier = Modifier.weight(1f).testTag("redeem_pro_up_button")
                    ) {
                        Text("Pro (${UltronPointsPolicy.PRO_REDEEM_UP_COST} UP)")
                    }
                }
            }
        }

        item {
            UltronGlassCard {
                Text("Manual UPI Payment & UTR Verification", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Pay to UPI ID:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(config.upiId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("ULTRON UPI", config.upiId))
                                viewModel.showBanner("Copied UPI ID: ${config.upiId}")
                            }
                        ) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UPI ID") }
                        IconButton(
                            onClick = {
                                val uri = Uri.parse(
                                    "upi://pay?pa=${Uri.encode(config.upiId)}&pn=${Uri.encode("CANNIES STUDIO")}&am=$selectedAmount&cu=INR"
                                )
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    .onFailure { viewModel.showBanner("No UPI app detected; pay ${config.upiId} manually and enter 12-digit UTR.") }
                            }
                        ) { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open UPI App") }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showQrZoom = true }
                        .testTag("plans_upi_qr_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "Scan Payment QR (Tap to Enlarge)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Image(
                            painter = painterResource(id = R.drawable.ultron_upi_qr),
                            contentDescription = "ULTRON UPI payment QR code",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("plans_upi_qr_image"),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                if (showQrZoom) {
                    Dialog(onDismissRequest = { showQrZoom = false }) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "Pay via UPI (${config.upiId})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))
                                Image(
                                    painter = painterResource(id = R.drawable.ultron_upi_qr),
                                    contentDescription = "Enlarged ULTRON UPI QR code",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 420.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Fit
                                )
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { showQrZoom = false }) {
                                    Text("Close")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedPlan == "BASIC",
                        onClick = { selectedPlan = "BASIC" },
                        label = { Text("BASIC (₹$selectedAmount)") }
                    )
                    FilterChip(
                        selected = selectedPlan == "PRO",
                        onClick = { selectedPlan = "PRO" },
                        label = { Text("PRO (₹$selectedAmount)") }
                    )
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = utrInput,
                    onValueChange = { utrInput = it.filter { c -> c.isDigit() }.take(12) },
                    label = { Text("12-Digit UPI UTR / Reference Number") },
                    placeholder = { Text("e.g. 412345678901") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("plans_utr_input")
                )

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (screenshotBitmap == null) "Attach Payment Screenshot (Optional)" else "Screenshot Attached ✓")
                }

                screenshotBitmap?.let { bmp ->
                    Spacer(Modifier.height(8.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "UPI screenshot preview",
                        modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!Regex("^[0-9]{12}$").matches(utrInput)) {
                            viewModel.showBanner("Enter an exact 12-digit numeric UTR.")
                            return@Button
                        }
                        submitting = true
                        scope.launch {
                            val b64 = screenshotBitmap?.let { ImageUtils.compressToBase64(it, 200_000) }
                            viewModel.ultronRepo.submitUpiPaymentRequest(
                                userName = profile?.fullName ?: "ULTRON User",
                                userEmail = "",
                                plan = selectedPlan,
                                amountInr = selectedAmount,
                                utr = utrInput,
                                screenshotBase64 = b64
                            ).onSuccess {
                                submitting = false
                                utrInput = ""
                                screenshotBitmap = null
                                viewModel.showBanner("Payment submitted (PENDING). Plan activates once an Admin approves.")
                            }.onFailure { err ->
                                submitting = false
                                viewModel.showBanner(err.localizedMessage ?: "Failed to submit payment")
                            }
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth().testTag("plans_submit_utr_button")
                ) {
                    Text(if (submitting) "Submitting..." else "Submit UTR for Admin Approval")
                }
            }
        }

        if (payments.isNotEmpty()) {
            item { Text("Your Payment History", style = MaterialTheme.typography.titleMedium) }
            items(payments, key = { it.utr }) { req ->
                val color = when (req.status) {
                    "APPROVED" -> Emerald
                    "REJECTED" -> CoralError
                    else -> AmberWarning
                }
                UltronGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${req.plan} · ₹${req.amountInr}", style = MaterialTheme.typography.titleSmall)
                            Text("UTR: ${req.utr}", style = MaterialTheme.typography.bodySmall)
                            if (req.rejectionReason.isNotBlank()) {
                                Text("Reason: ${req.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = CoralError)
                            }
                        }
                        StatusPill(label = req.status, color = color)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PlanTierCard(
    name: String,
    price: String,
    tokensInfo: String,
    highlights: List<String>,
    isCurrent: Boolean,
    selected: Boolean,
    onSelect: () -> Unit
) {
    UltronGlassCard(
        onClick = if (name != "FREE") onSelect else null,
        border = BorderStroke(
            width = if (selected || isCurrent) 1.5.dp else 1.dp,
            color = when {
                isCurrent -> Emerald
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(name, style = MaterialTheme.typography.titleLarge)
                Text(price, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (isCurrent) {
                StatusPill(label = "Active", color = Emerald)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(tokensInfo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(6.dp))
        highlights.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(h, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
