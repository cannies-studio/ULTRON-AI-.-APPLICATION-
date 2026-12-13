package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.UltronStrings
import com.example.model.UserProfile
import com.example.ui.theme.LocalCardDensityDp
import com.example.ui.theme.ultronCardBorder
import com.example.ui.theme.ultronCardColors

enum class MainTab(val route: String, val testTag: String) {
    HOME("home", "nav_home"),
    ULTRON_AI("ultron_ai", "nav_ultron_ai"),
    FOCUS("focus", "nav_focus"),
    TASKS("tasks", "nav_tasks"),
    AWARDS("awards", "nav_awards"),
    PLANS("plans", "nav_plans"),
    PROFILE("profile", "nav_profile");

    fun label(strings: UltronStrings): String = when (this) {
        HOME -> strings.tabHome
        ULTRON_AI -> strings.tabAi
        FOCUS -> strings.tabFocus
        TASKS -> strings.tabTasks
        AWARDS -> strings.tabAwards
        PLANS -> strings.tabPlans
        PROFILE -> strings.tabProfile
    }

    fun icon(selected: Boolean): ImageVector = when (this) {
        HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        ULTRON_AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
        FOCUS -> if (selected) Icons.Filled.Timer else Icons.Outlined.Timer
        TASKS -> if (selected) Icons.Filled.TaskAlt else Icons.Outlined.TaskAlt
        AWARDS -> if (selected) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents
        PLANS -> if (selected) Icons.Filled.WorkspacePremium else Icons.Outlined.WorkspacePremium
        PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    }
}

@Composable
fun UltronGlassCard(
    modifier: Modifier = Modifier,
    border: BorderStroke = ultronCardBorder(),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val densityPadding = LocalCardDensityDp.current
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = ultronCardColors(),
            border = border
        ) {
            Column(modifier = Modifier.padding(densityPadding), content = content)
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = ultronCardColors(),
            border = border
        ) {
            Column(modifier = Modifier.padding(densityPadding), content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltronTopBar(
    title: String,
    profile: UserProfile?,
    isAdmin: Boolean,
    pendingCount: Int,
    onNotificationsClick: () -> Unit,
    onAdminClick: () -> Unit,
    onAvatarClick: () -> Unit,
    leadingContent: @Composable (() -> Unit)? = null
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!profile?.schoolName.isNullOrBlank()) {
                    Text(
                        text = profile?.schoolName.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (leadingContent != null) leadingContent()
        },
        actions = {
            if (isAdmin) {
                IconButton(
                    onClick = onAdminClick,
                    modifier = Modifier.testTag("topbar_admin_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (pendingCount > 0) {
                                Badge { Text(pendingCount.toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = "Admin Dashboard",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier.testTag("topbar_notifications_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = "Notifications"
                )
            }
            Surface(
                onClick = onAvatarClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(36.dp)
                    .testTag("topbar_avatar_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = (profile?.nickname?.firstOrNull() ?: profile?.fullName?.firstOrNull() ?: 'U').uppercaseChar().toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        )
    )
}

@Composable
fun UltronBottomBar(
    currentTab: MainTab,
    strings: UltronStrings,
    onSelect: (MainTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 0.dp
    ) {
        MainTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                    Icon(
                        imageVector = tab.icon(selected),
                        contentDescription = tab.label(strings),
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label(strings),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

@Composable
fun UltronNavigationRail(
    currentTab: MainTab,
    strings: UltronStrings,
    onSelect: (MainTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    ) {
        Spacer(Modifier.height(12.dp))
        MainTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                    Icon(
                        imageVector = tab.icon(selected),
                        contentDescription = tab.label(strings)
                    )
                },
                label = { Text(tab.label(strings), maxLines = 1) }
            )
        }
    }
}

fun formatTokenCount(tokens: Long, unlimitedLabel: String): String {
    if (tokens >= Long.MAX_VALUE / 8) return unlimitedLabel
    return when {
        tokens >= 1_000_000_000L -> String.format("%.2fB", tokens / 1_000_000_000.0)
        tokens >= 1_000_000L -> String.format("%.2fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> String.format("%.1fK", tokens / 1_000.0)
        else -> tokens.toString()
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
