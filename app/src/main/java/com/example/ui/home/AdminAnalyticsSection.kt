package com.example.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ProviderHealthSnapshot
import com.example.data.ProviderHealthStatus
import com.example.model.AdminNotice
import com.example.model.AnalyticsEvent
import com.example.model.PaymentRequest
import com.example.model.School
import com.example.model.TokenUsageRecord
import com.example.model.UsageDaily
import com.example.model.UsageLog
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.ui.components.StatusPill
import com.example.ui.components.UltronGlassCard
import com.example.ui.components.formatTokenCount
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.Emerald
import com.example.ui.theme.SkyBlue

data class ChartSlice(
    val label: String,
    val value: Long,
    val color: Color
)

data class AdminAnalyticsSummary(
    val totalUsers: Int,
    val usersByRole: List<ChartSlice>,
    val subscriptionsByPlan: List<ChartSlice>,
    val dailySorted: List<UsageDaily>,
    val tokensByFeature: List<ChartSlice>,
    val totalTokensAllTime: Long,
    val totalRevenueInr: Long,
    val totalApprovedPayments: Int,
    val pendingVerifications: Int,
    val pendingPayments: Int,
    val pendingSchools: Int,
    val unresolvedNotices: Int,
    val aiByCategory: List<ChartSlice> = emptyList(),
    val aiEstimatedTokens: Long = 0L,
    val aiChargedTokens: Long = 0L,
    val aiErrorCount: Int = 0,
    val aiSuccessCount: Int = 0,
    val aiAvgLatencyMs: Long = 0L
)

fun computeAdminAnalytics(
    users: List<UserProfile>,
    usageLogs: List<UsageLog>,
    usageDaily: List<UsageDaily>,
    payments: List<PaymentRequest>,
    verifications: List<VerificationRequest>,
    notices: List<AdminNotice>,
    schools: List<School>,
    analyticsEvents: List<AnalyticsEvent> = emptyList(),
    tokenUsage: List<TokenUsageRecord> = emptyList()
): AdminAnalyticsSummary {
    val studentCount = users.count { it.role == "STUDENT" }.toLong()
    val parentCount = users.count { it.role == "PARENT" }.toLong()
    val teacherCount = users.count { it.role == "TEACHER" }.toLong()
    val principalCount = users.count { it.role == "PRINCIPAL" }.toLong()

    val roleSlices = listOf(
        ChartSlice("Student", studentCount, SkyBlue),
        ChartSlice("Parent", parentCount, Emerald),
        ChartSlice("Teacher", teacherCount, AmberWarning),
        ChartSlice("Principal", principalCount, Color(0xFFA855F7))
    )

    val freeCount = users.count { it.plan == "FREE" || it.plan.isBlank() }.toLong()
    val basicCount = users.count { it.plan == "BASIC" }.toLong()
    val proCount = users.count { it.plan == "PRO" }.toLong()

    val planSlices = listOf(
        ChartSlice("FREE", freeCount, Color(0xFF64748B)),
        ChartSlice("BASIC", basicCount, SkyBlue),
        ChartSlice("PRO", proCount, Emerald)
    )

    val dailySorted = usageDaily.sortedBy { it.dateKey }.takeLast(7)

    val featureColors = mapOf(
        "CHAT" to SkyBlue,
        "IMAGE" to Color(0xFFA855F7),
        "VIDEO" to CoralError,
        "QUIZ" to Emerald,
        "FLASHCARD" to AmberWarning,
        "SYLLABUS" to Color(0xFF06B6D4),
        "FOCUS" to Color(0xFFFB7185)
    )
    val featureTotals = usageLogs
        .groupBy { it.feature.ifBlank { "CHAT" } }
        .map { (feature, items) ->
            ChartSlice(
                label = feature,
                value = items.sumOf { it.tokensCharged },
                color = featureColors[feature] ?: SkyBlue
            )
        }
        .sortedByDescending { it.value }

    val dailyTokens = usageDaily.sumOf { it.totalTokens }
    val logTokens = usageLogs.sumOf { it.tokensCharged }
    val totalTokensAllTime = maxOf(dailyTokens, logTokens)

    val approvedPayments = payments.filter { it.status == "APPROVED" }
    val dailyRevenue = usageDaily.sumOf { it.revenueInr }
    val approvedPaymentRevenue = approvedPayments.sumOf { it.amountInr }
    val totalRevenueInr = maxOf(dailyRevenue, approvedPaymentRevenue)

    val catColors = mapOf(
        "CODING" to SkyBlue,
        "REASONING_MATHS" to Emerald,
        "CREATIVE" to Color(0xFFA855F7),
        "VISION" to AmberWarning,
        "GENERAL" to Color(0xFF06B6D4)
    )
    val aiByCategory = analyticsEvents
        .filter { it.success }
        .groupBy { it.category.ifBlank { "GENERAL" } }
        .map { (cat, list) ->
            ChartSlice(cat, list.size.toLong(), catColors[cat] ?: SkyBlue)
        }
        .sortedByDescending { it.value }
    val aiEstimatedTokens = maxOf(
        tokenUsage.sumOf { it.tokensEstimated },
        analyticsEvents.sumOf { it.tokensEstimated }
    )
    val aiChargedTokens = maxOf(
        tokenUsage.sumOf { it.tokensCharged },
        analyticsEvents.sumOf { it.tokensCharged }
    )
    val aiErrorCount = analyticsEvents.count { !it.success }
    val aiSuccessCount = analyticsEvents.count { it.success }
    val latencies = analyticsEvents.map { it.latencyMs }.filter { it > 0L }
    val aiAvgLatencyMs = if (latencies.isNotEmpty()) latencies.average().toLong() else 0L

    return AdminAnalyticsSummary(
        totalUsers = users.size,
        usersByRole = roleSlices,
        subscriptionsByPlan = planSlices,
        dailySorted = dailySorted,
        tokensByFeature = featureTotals,
        totalTokensAllTime = totalTokensAllTime,
        totalRevenueInr = totalRevenueInr,
        totalApprovedPayments = maxOf(usageDaily.sumOf { it.paymentsApproved }.toInt(), approvedPayments.size),
        pendingVerifications = verifications.count { it.status == "PENDING_REVIEW" },
        pendingPayments = payments.count { it.status == "PENDING" },
        pendingSchools = schools.count { it.status == "PENDING" },
        unresolvedNotices = notices.count { !it.resolved },
        aiByCategory = aiByCategory,
        aiEstimatedTokens = aiEstimatedTokens,
        aiChargedTokens = aiChargedTokens,
        aiErrorCount = aiErrorCount,
        aiSuccessCount = aiSuccessCount,
        aiAvgLatencyMs = aiAvgLatencyMs
    )
}

@Composable
fun AdminAnalyticsCards(
    users: List<UserProfile>,
    usageLogs: List<UsageLog>,
    usageDaily: List<UsageDaily>,
    payments: List<PaymentRequest>,
    verifications: List<VerificationRequest>,
    notices: List<AdminNotice>,
    schools: List<School>,
    analyticsEvents: List<AnalyticsEvent> = emptyList(),
    tokenUsage: List<TokenUsageRecord> = emptyList(),
    providerHealth: List<ProviderHealthSnapshot> = emptyList()
) {
    val summary = remember(users, usageLogs, usageDaily, payments, verifications, notices, schools, analyticsEvents, tokenUsage) {
        computeAdminAnalytics(users, usageLogs, usageDaily, payments, verifications, notices, schools, analyticsEvents, tokenUsage)
    }

    // 1. Pending Approvals Queue Chart
    val totalPending = summary.pendingVerifications + summary.pendingPayments +
        summary.pendingSchools + summary.unresolvedNotices
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_pending_approvals")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pending Approvals", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = "$totalPending open",
                color = if (totalPending > 0) AmberWarning else Emerald
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalBarSeries(
            slices = listOf(
                ChartSlice("ID Reviews", summary.pendingVerifications.toLong(), SkyBlue),
                ChartSlice("UPI Payments", summary.pendingPayments.toLong(), AmberWarning),
                ChartSlice("New Schools", summary.pendingSchools.toLong(), Emerald),
                ChartSlice("Admin Notices", summary.unresolvedNotices.toLong(), CoralError)
            )
        )
    }

    // 2. Users by Role Chart
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_users_by_role")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Users by Role", style = MaterialTheme.typography.titleMedium)
            Text(
                "${summary.totalUsers} total",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        DonutAndLegend(slices = summary.usersByRole)
    }

    // 3. Subscriptions by Plan Chart
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_subscriptions")) {
        Text("Subscriptions by Plan", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        HorizontalBarSeries(slices = summary.subscriptionsByPlan)
    }

    // 4. Daily Usage Chart (UsageDaily + UsageLogs breakdown)
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_daily_usage")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily Token Usage", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = "${formatTokenCount(summary.totalTokensAllTime, "Unlimited")} tokens",
                color = SkyBlue
            )
        }
        Spacer(Modifier.height(8.dp))
        if (summary.dailySorted.isEmpty()) {
            Text(
                "No daily usage rollups recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            DailyBarCanvasChart(
                labels = summary.dailySorted.map { it.dateKey.takeLast(5) },
                values = summary.dailySorted.map { it.totalTokens },
                barColor = SkyBlue
            )
            val latest = summary.dailySorted.last()
            Spacer(Modifier.height(6.dp))
            Text(
                "Latest (${latest.dateKey}): ${latest.activeUsers} active · ${latest.newUsers} new signups",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (summary.tokensByFeature.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Recent Usage by Feature", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            HorizontalBarSeries(slices = summary.tokensByFeature)
        }
    }

    // 5. Revenue Chart
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_revenue")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Approved Revenue", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = "₹${summary.totalRevenueInr} (${summary.totalApprovedPayments} paid)",
                color = Emerald
            )
        }
        Spacer(Modifier.height(8.dp))
        if (summary.dailySorted.isEmpty()) {
            Text(
                "No daily revenue entries yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            DailyBarCanvasChart(
                labels = summary.dailySorted.map { it.dateKey.takeLast(5) },
                values = summary.dailySorted.map { it.revenueInr },
                barColor = Emerald
            )
        }
    }

    // 6. AI Usage by Category, Estimated vs Charged Tokens & Errors (Admin Only)
    UltronGlassCard(modifier = Modifier.testTag("admin_chart_ai_engine")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ultron AI Engine Telemetry", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = "${summary.aiSuccessCount} ok · ${summary.aiErrorCount} errs",
                color = if (summary.aiErrorCount > 0) AmberWarning else Emerald
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Estimated: ${formatTokenCount(summary.aiEstimatedTokens, "0")} · Charged: ${formatTokenCount(summary.aiChargedTokens, "0")} · Avg Latency: ${summary.aiAvgLatencyMs}ms",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (summary.aiByCategory.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            HorizontalBarSeries(slices = summary.aiByCategory)
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                "No categorized AI events recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val recentErrors = analyticsEvents.filter { !it.success }.take(5)
        if (recentErrors.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Recent Failover / Error Events", style = MaterialTheme.typography.labelLarge, color = CoralError)
            recentErrors.forEach { evt ->
                Text(
                    "• ${evt.provider} (${evt.model}) HTTP ${evt.errorCode}: ${evt.errorMessage.take(70)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralError
                )
            }
        }
    }

    // 7. Provider Health Matrix (Admin Only — never shown to students)
    if (providerHealth.isNotEmpty()) {
        UltronGlassCard(modifier = Modifier.testTag("admin_chart_provider_health")) {
            Text("Provider Health Matrix (Admin Only)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                providerHealth.forEach { snap ->
                    val statusColor = when (snap.status) {
                        ProviderHealthStatus.HEALTHY -> Emerald
                        ProviderHealthStatus.COOLDOWN -> AmberWarning
                        ProviderHealthStatus.DISABLED_AUTH -> CoralError
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(snap.providerId, style = MaterialTheme.typography.labelLarge)
                            Text(
                                "OK: ${snap.successCount} · Fail: ${snap.failureCount} · ${snap.lastLatencyMs}ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = snap.status.name, color = statusColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalBarSeries(slices: List<ChartSlice>) {
    val maxVal = slices.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slices.forEach { slice ->
            val ratio = (slice.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(slice.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(slice.value.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (slice.value == 0L) 0.02f else ratio.coerceAtLeast(0.04f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(slice.color)
                    )
                }
            }
        }
    }
}

@Composable
private fun DonutAndLegend(slices: List<ChartSlice>) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(96.dp)) {
            var startAngle = -90f
            val anyData = slices.any { it.value > 0L }
            if (!anyData) {
                drawArc(
                    color = Color.Gray.copy(alpha = 0.25f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 20f)
                )
            } else {
                slices.forEach { s ->
                    if (s.value > 0L) {
                        val sweep = (s.value.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = s.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 20f)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.forEach { s ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(s.color)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(s.label, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${s.value}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DailyBarCanvasChart(
    labels: List<String>,
    values: List<Long>,
    barColor: Color
) {
    val maxVal = values.maxOfOrNull { it }?.coerceAtLeast(1L) ?: 1L
    val axisColor = MaterialTheme.colorScheme.outline
    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val count = values.size.coerceAtLeast(1)
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * 0.56f).coerceAtLeast(10f)
            val usableH = size.height - 12f
            drawLine(
                color = axisColor,
                start = Offset(0f, size.height - 2f),
                end = Offset(size.width, size.height - 2f),
                strokeWidth = 2f
            )
            values.forEachIndexed { idx, v ->
                val frac = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = (usableH * frac).coerceAtLeast(if (v > 0L) 8f else 3f)
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - 2f - barH
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            labels.forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
