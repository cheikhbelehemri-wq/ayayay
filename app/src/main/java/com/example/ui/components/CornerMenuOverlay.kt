package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.TabularNumsFeature

data class CornerMenuDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isActive: Boolean,
    val showDot: Boolean = false,
    val testTag: String
)

/**
 * Lightweight GPU-accelerated animated floating corner menu overlay.
 * Anchored at TopEnd (top-left in RTL Arabic, top-right in LTR English) so it never collides
 * with screen titles or back arrows. All animations run purely inside graphicsLayer for zero jank.
 */
@Composable
fun CornerMenuOverlay(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onDismiss: () -> Unit,
    currentUsername: String?,
    totalLoggedFiles: Int,
    destinations: List<CornerMenuDestination>,
    onSelectDestination: (String) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalVaultStrings.current
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    BackHandler(enabled = expanded) { onDismiss() }

    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cornerMenuProgress"
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (expanded) 0.34f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "cornerMenuScrim"
    )

    val hasAnyDot = remember(destinations) { destinations.any { it.showDot && !it.isActive } }

    Box(modifier = modifier.fillMaxSize()) {
        // Soft dimmed scrim when menu is open — only clickable while open so zero touch interference.
        if (expanded || scrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrimAlpha }
                    .background(Color.Black)
                    .then(
                        if (expanded) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = onDismiss
                            )
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // TopEnd anchor container (menu popover + morphing trigger button)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 12.dp, start = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Morphing "=" ↔ "×" circular/soft-square trigger button
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (expanded) cs.onSurface else cs.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (expanded) cs.onSurface else cs.outlineVariant
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleExpanded()
                        }
                        .testTag("corner_menu_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val lineColor = if (expanded) cs.surface else cs.onSurface
                        // Top bar -> rotates +45deg
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationY = (progress * 3.5f - 3.5f).dp.toPx()
                                    rotationZ = progress * 45f
                                }
                                .width(18.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(lineColor)
                        )
                        // Bottom bar -> rotates -45deg
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationY = (-progress * 3.5f + 3.5f).dp.toPx()
                                    rotationZ = -progress * 45f
                                }
                                .width(18.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(lineColor)
                        )
                    }
                }

                // Subtle terracotta indicator dot when a follower queue is in progress
                if (hasAnyDot && !expanded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(cs.primary)
                    )
                }
            }

            // Floating Warm Paper Popover Panel
            if (expanded || progress > 0.02f) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .width(264.dp)
                        .graphicsLayer {
                            alpha = progress.coerceIn(0f, 1f)
                            val scale = 0.9f + (0.1f * progress)
                            scaleX = scale
                            scaleY = scale
                            translationY = (1f - progress) * -10.dp.toPx()
                            transformOrigin = TransformOrigin(if (isRtl) 0f else 1f, 0f)
                        }
                        .testTag("corner_menu_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Identity Header (reads REAL username from export files; falls back cleanly to app name)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val displayHandle = currentUsername?.trim()?.takeIf { it.isNotEmpty() }?.let { "@$it" }
                                    ?: strings.appName
                                Text(
                                    text = displayHandle,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFeatureSettings = TabularNumsFeature
                                    ),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (totalLoggedFiles > 0) {
                                    Text(
                                        text = "${formatCount(totalLoggedFiles)} ${strings.totalArchiveLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TabularNumsFeature
                                        ),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            // Quick Light/Dark Toggle
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleTheme()
                                },
                                modifier = Modifier.testTag("corner_menu_theme_toggle")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.surfaceVariant,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                            contentDescription = strings.themeLabel,
                                            tint = cs.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = cs.outlineVariant,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )

                        // Navigation Destination Rows
                        destinations.forEach { dest ->
                            val rowBg = if (dest.isActive) cs.primaryContainer else Color.Transparent
                            val rowInk = if (dest.isActive) cs.onPrimaryContainer else cs.onSurface
                            val iconTint = if (dest.isActive) cs.primary else cs.onSurfaceVariant

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectDestination(dest.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag(dest.testTag),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (dest.isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = rowInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (dest.showDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(cs.primary)
                                    )
                                } else if (dest.isActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(cs.primary)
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

/**
 * Helper to build the canonical InstInfo corner menu destination list cleanly.
 */
fun buildCornerDestinations(
    currentRoute: String?,
    hasActiveQueue: Boolean,
    labels: Map<String, String>,
    hasActiveActivityQueue: Boolean = false
): List<CornerMenuDestination> = listOf(
    CornerMenuDestination("home", labels["home"].orEmpty(), Icons.Filled.Home, currentRoute == "home", testTag = "menu_nav_home"),
    CornerMenuDestination("profile", labels["profile"].orEmpty(), Icons.Filled.Person, currentRoute == "profile", testTag = "menu_nav_profile"),
    CornerMenuDestination("followers", labels["followers"].orEmpty(), Icons.Filled.Group, currentRoute == "followers", showDot = hasActiveQueue, testTag = "menu_nav_followers"),
    CornerMenuDestination("messages", labels["messages"].orEmpty(), Icons.Filled.ChatBubble, currentRoute == "messages" || currentRoute?.startsWith("chat/") == true, testTag = "menu_nav_messages"),
    CornerMenuDestination("gallery", labels["gallery"].orEmpty(), Icons.Filled.PhotoLibrary, currentRoute == "gallery", testTag = "menu_nav_gallery"),
    CornerMenuDestination("activity", labels["activity"].orEmpty(), Icons.Filled.History, currentRoute == "activity", showDot = hasActiveActivityQueue, testTag = "menu_nav_activity"),
    CornerMenuDestination("search", labels["search"].orEmpty(), Icons.Filled.Search, currentRoute == "search", testTag = "menu_nav_search"),
    CornerMenuDestination("diagnostics", labels["diagnostics"].orEmpty(), Icons.Filled.MonitorHeart, currentRoute == "diagnostics", testTag = "menu_nav_diagnostics"),
    CornerMenuDestination("settings", labels["settings"].orEmpty(), Icons.Filled.Settings, currentRoute == "settings", testTag = "menu_nav_settings")
)
