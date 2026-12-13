package com.example.ui.home

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ImageUtils
import com.example.model.FocusMode
import com.example.model.PlanDefinition
import com.example.model.PlanTier
import com.example.model.PlatformConfig
import com.example.model.PrivateVerification
import com.example.model.UltronPointsPolicy
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.viewmodel.UltronAppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: UltronAppViewModel,
    config: PlatformConfig,
    onBack: () -> Unit
) {
    val isAdmin by viewModel.isAdminFlow.collectAsState()
    if (!isAdmin) {
        BackHandler { onBack() }
        return
    }
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    val verifications by viewModel.adminVerificationRequests.collectAsState()
    val notices by viewModel.adminNotices.collectAsState()
    val payments by viewModel.adminPaymentRequests.collectAsState()
    val schools by viewModel.schools.collectAsState()
    val users by viewModel.adminUsers.collectAsState()
    val auditLogs by viewModel.adminAuditLogs.collectAsState()
    val usageLogs by viewModel.adminUsageLogs.collectAsState()
    val usageDaily by viewModel.adminUsageDaily.collectAsState()
    val analyticsEvents by viewModel.adminAnalyticsEvents.collectAsState()
    val tokenUsage by viewModel.adminTokenUsage.collectAsState()
    val planDefs by viewModel.plans.collectAsState()

    var adminTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Analytics", "Verify", "Payments", "Users", "Config", "Logs")

    var inspectedVerification by remember { mutableStateOf<PrivateVerification?>(null) }
    var actionReason by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    var upiInput by remember(config.upiId) { mutableStateOf(config.upiId) }
    var examEndInput by remember(config.examEndDate) { mutableStateOf(config.examEndDate) }
    var proFirstInput by remember(config.proFirstPrice) { mutableStateOf(config.proFirstPrice.toString()) }
    var basicFirstInput by remember(config.basicFirstPrice) { mutableStateOf(config.basicFirstPrice.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopAppBar(
            title = { Text("ULTRON Admin Console") },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close Admin")
                }
            }
        )

        ScrollableTabRow(selectedTabIndex = adminTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(selected = adminTab == idx, onClick = { adminTab = idx }, text = { Text(label) })
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (adminTab) {
                0 -> {
                    item(key = "analytics_charts") {
                        AdminAnalyticsCards(
                            users = users,
                            usageLogs = usageLogs,
                            usageDaily = usageDaily,
                            payments = payments,
                            verifications = verifications,
                            notices = notices,
                            schools = schools,
                            analyticsEvents = analyticsEvents,
                            tokenUsage = tokenUsage,
                            providerHealth = viewModel.providerHealthSnapshots()
                        )
                    }
                }

                1 -> {
                    item {
                        UltronGlassCard {
                            Text("Pending Admin Notices (${notices.count { !it.resolved }})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Includes teachers who logged in without an ID card and new school portal requests.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(notices.filter { !it.resolved }, key = { it.id }) { notice ->
                        UltronGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(notice.title, style = MaterialTheme.typography.titleSmall)
                                    Text(notice.message, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { scope.launch { viewModel.ultronRepo.adminResolveNotice(notice.id) } }) {
                                    Text("Resolve")
                                }
                            }
                        }
                    }

                    item { Text("School Approvals (${schools.size})", style = MaterialTheme.typography.titleMedium) }
                    items(schools.filter { it.status == "PENDING" }, key = { it.id }) { school ->
                        UltronGlassCard {
                            Text("${school.name} (${school.city})", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { scope.launch { viewModel.ultronRepo.adminReviewSchool(school.id, "APPROVED") } }) {
                                    Text("Approve School")
                                }
                                OutlinedButton(onClick = { scope.launch { viewModel.ultronRepo.adminReviewSchool(school.id, "REJECTED") } }) {
                                    Text("Reject")
                                }
                            }
                        }
                    }

                    item { Text("ID Verification Queue (${verifications.size})", style = MaterialTheme.typography.titleMedium) }
                    item {
                        OutlinedTextField(
                            value = actionReason,
                            onValueChange = { actionReason = it },
                            label = { Text("Optional review/rejection reason") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(verifications, key = { it.id }) { req ->
                        UltronGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${req.userName} (${req.role})", style = MaterialTheme.typography.titleSmall)
                                    Text("${req.schoolName} · ID: ${req.idNumber.ifBlank { "None" }}", style = MaterialTheme.typography.bodySmall)
                                    Text(req.ocrSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = req.status,
                                    color = when (req.status) {
                                        "VERIFIED" -> Emerald
                                        "REJECTED" -> CoralError
                                        else -> AmberWarning
                                    }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (req.hasIdCard) {
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            viewModel.ultronRepo.getPrivateIdCardForAdmin(req.uid)
                                                .onSuccess { inspectedVerification = it }
                                                .onFailure { viewModel.showBanner(it.localizedMessage ?: "Failed to load private ID") }
                                        }
                                    }) {
                                        Icon(Icons.Filled.Badge, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("View ID")
                                    }
                                }
                                Button(onClick = {
                                    scope.launch {
                                        viewModel.ultronRepo.adminReviewVerification(req.id, req.uid, "VERIFIED", actionReason.ifBlank { "Verified by Admin" })
                                    }
                                }) { Text("Approve") }
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        viewModel.ultronRepo.adminReviewVerification(req.id, req.uid, "REJECTED", actionReason.ifBlank { "ID mismatch" })
                                    }
                                }) { Text("Reject") }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        OutlinedTextField(
                            value = actionReason,
                            onValueChange = { actionReason = it },
                            label = { Text("Payment rejection reason (if rejecting)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(payments, key = { it.utr }) { p ->
                        val shotBmp = remember(p.screenshotBase64) { ImageUtils.decodeBase64(p.screenshotBase64) }
                        UltronGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${p.plan} · ₹${p.amountInr} · ${p.userName}", style = MaterialTheme.typography.titleSmall)
                                    Text("UTR: ${p.utr} (${p.userEmail})", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(
                                    label = p.status,
                                    color = when (p.status) {
                                        "APPROVED" -> Emerald
                                        "REJECTED" -> CoralError
                                        else -> AmberWarning
                                    }
                                )
                            }
                            if (shotBmp != null) {
                                Spacer(Modifier.height(6.dp))
                                Image(
                                    bitmap = shotBmp.asImageBitmap(),
                                    contentDescription = "Payment screenshot",
                                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (p.status == "PENDING") {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        scope.launch { viewModel.ultronRepo.adminReviewPayment(p, true, "", config) }
                                    }) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve 30d")
                                    }
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            viewModel.ultronRepo.adminReviewPayment(
                                                p,
                                                false,
                                                actionReason.ifBlank { "Invalid UTR or mismatch" },
                                                config
                                            )
                                        }
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search users by name or school") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val filteredUsers = users.filter {
                        searchQuery.isBlank() ||
                            it.fullName.contains(searchQuery, ignoreCase = true) ||
                            it.schoolName.contains(searchQuery, ignoreCase = true)
                    }
                    items(filteredUsers.take(40), key = { it.uid.ifBlank { it.id } }) { u ->
                        AdminUserCard(
                            user = u,
                            onGrantPro = {
                                scope.launch {
                                    viewModel.ultronRepo.adminUpdateUserAccount(
                                        targetUid = u.uid.ifBlank { u.id },
                                        newRole = u.role,
                                        newPlan = PlanTier.PRO.name,
                                        newTokensLimit = 1_000_000_000_000L,
                                        suspended = false
                                    )
                                }
                            },
                            onToggleSuspend = {
                                scope.launch {
                                    viewModel.ultronRepo.adminUpdateUserAccount(
                                        targetUid = u.uid.ifBlank { u.id },
                                        newRole = u.role,
                                        newPlan = u.plan,
                                        newTokensLimit = u.tokensLimit,
                                        suspended = !u.suspended
                                    )
                                }
                            }
                        )
                    }
                }

                4 -> {
                    item {
                        UltronGlassCard {
                            Text("Focus Exam Mode Switch (Logged in auditLogs)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = examEndInput,
                                onValueChange = { examEndInput = it },
                                label = { Text("Exam End Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FocusMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = config.focusMode == m.name,
                                        onClick = {
                                            scope.launch {
                                                viewModel.ultronRepo.adminChangeFocusMode(m.name, examEndInput, config)
                                            }
                                        },
                                        label = { Text(m.label) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        UltronGlassCard {
                            Text("Platform & UPI Configuration", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = upiInput,
                                onValueChange = { upiInput = it },
                                label = { Text("Merchant UPI ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = basicFirstInput,
                                    onValueChange = { basicFirstInput = it.filter { c -> c.isDigit() } },
                                    label = { Text("Basic 1st Mo INR") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = proFirstInput,
                                    onValueChange = { proFirstInput = it.filter { c -> c.isDigit() } },
                                    label = { Text("Pro 1st Mo INR") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        viewModel.ultronRepo.adminUpdatePlatformConfig(
                                            config.copy(
                                                upiId = upiInput.trim(),
                                                basicFirstPrice = basicFirstInput.toLongOrNull() ?: config.basicFirstPrice,
                                                proFirstPrice = proFirstInput.toLongOrNull() ?: config.proFirstPrice
                                            )
                                        ).onSuccess { viewModel.showBanner("Platform config updated.") }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save Config") }
                        }
                    }

                    item {
                        val defaultPlans = listOf(
                            PlanDefinition(
                                name = "FREE",
                                monthlyTokenLimit = config.freeTokens,
                                firstMonthInr = 0L,
                                monthlyInr = 0L,
                                upRedeemCost = 0L,
                                dailyFocusNormal = 2L,
                                dailyFocusExam = 2L,
                                description = "2 Daily Focus sessions & core AI tools"
                            ),
                            PlanDefinition(
                                name = "BASIC",
                                monthlyTokenLimit = config.basicTokens,
                                firstMonthInr = config.basicFirstPrice,
                                monthlyInr = config.basicMonthlyPrice,
                                upRedeemCost = UltronPointsPolicy.BASIC_REDEEM_UP_COST,
                                dailyFocusNormal = 2L,
                                dailyFocusExam = 5L,
                                description = "Up to 5 Daily Focus in Exam Mode"
                            ),
                            PlanDefinition(
                                name = "PRO",
                                monthlyTokenLimit = 1_000_000_000_000L,
                                firstMonthInr = config.proFirstPrice,
                                monthlyInr = config.proMonthlyPrice,
                                upRedeemCost = UltronPointsPolicy.PRO_REDEEM_UP_COST,
                                dailyFocusNormal = 2L,
                                dailyFocusExam = 10L,
                                description = "Unlimited tokens & Priority Routing"
                            )
                        )
                        val editablePlans = defaultPlans.map { def ->
                            planDefs.firstOrNull { it.name == def.name } ?: def
                        }
                        UltronGlassCard(modifier = Modifier.testTag("admin_plans_manager_card")) {
                            Text("Plans Manager (/plans)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            editablePlans.forEach { p ->
                                var limitInput by remember(p.name, p.monthlyTokenLimit) { mutableStateOf(p.monthlyTokenLimit.toString()) }
                                var monthlyPriceInput by remember(p.name, p.monthlyInr) { mutableStateOf(p.monthlyInr.toString()) }
                                var upCostInput by remember(p.name, p.upRedeemCost) { mutableStateOf(p.upRedeemCost.toString()) }
                                Text("${p.name} Tier", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = limitInput,
                                        onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Token Limit") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = monthlyPriceInput,
                                        onValueChange = { monthlyPriceInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("₹/mo") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    OutlinedTextField(
                                        value = upCostInput,
                                        onValueChange = { upCostInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("UP Cost") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.ultronRepo.adminSavePlan(
                                                p.copy(
                                                    monthlyTokenLimit = limitInput.toLongOrNull() ?: p.monthlyTokenLimit,
                                                    monthlyInr = monthlyPriceInput.toLongOrNull() ?: p.monthlyInr,
                                                    upRedeemCost = upCostInput.toLongOrNull() ?: p.upRedeemCost
                                                )
                                            ).onSuccess { viewModel.showBanner("Saved ${p.name} plan settings.") }
                                                .onFailure { viewModel.showBanner(it.localizedMessage ?: "Failed to save plan.") }
                                        }
                                    }
                                ) { Text("Update ${p.name}") }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }

                else -> {
                    items(auditLogs, key = { it.id }) { log ->
                        UltronGlassCard {
                            Text("${log.action} · ${log.targetId}", style = MaterialTheme.typography.titleSmall)
                            Text("By ${log.actorEmail}: ${log.details}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    inspectedVerification?.let { priv ->
        val bmp: Bitmap? = remember(priv.idCardBase64) { ImageUtils.decodeBase64(priv.idCardBase64) }
        AlertDialog(
            onDismissRequest = { inspectedVerification = null },
            title = { Text("Private ID Inspection (Owner + Admin Only)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Uploaded school ID card",
                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("No ID card image stored.")
                    }
                    Text("Email: ${priv.email}")
                    Text("OCR Name: ${priv.ocrName} · School: ${priv.ocrSchool}")
                    Text("OCR ID: ${priv.ocrIdNumber} · Aadhaar flag: ${priv.aadhaarDetected}")
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedVerification = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfile,
    onGrantPro: () -> Unit,
    onToggleSuspend: () -> Unit
) {
    UltronGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${user.fullName} (${user.role})", style = MaterialTheme.typography.titleSmall)
                Text("${user.schoolName} · Plan ${user.plan} · Tokens used ${user.tokensUsed}", style = MaterialTheme.typography.bodySmall)
            }
            StatusPill(
                label = if (user.suspended) "Suspended" else user.verificationStatus,
                color = if (user.suspended) CoralError else Emerald
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (user.plan != PlanTier.PRO.name) {
                OutlinedButton(onClick = onGrantPro) { Text("Grant PRO") }
            }
            OutlinedButton(onClick = onToggleSuspend) {
                Text(if (user.suspended) "Unsuspend" else "Suspend")
            }
        }
    }
}
