package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.GlassHighlightTop
import com.example.ui.theme.GlassListenPillBg
import com.example.ui.theme.GlassListenPillBorder
import com.example.ui.theme.GlassRowBorder
import com.example.ui.theme.GlassRowEnd
import com.example.ui.theme.GlassRowMid
import com.example.ui.theme.GlassRowStart
import com.example.ui.theme.VoiceAmberBaseBottom
import com.example.ui.theme.VoiceAmberBaseTop
import com.example.ui.theme.VoiceAmberBorder
import com.example.ui.theme.VoiceAmberGlowA
import com.example.ui.theme.VoiceAmberGlowB
import com.example.ui.theme.VoiceEmeraldBaseBottom
import com.example.ui.theme.VoiceEmeraldBaseTop
import com.example.ui.theme.VoiceEmeraldBorder
import com.example.ui.theme.VoiceEmeraldGlowA
import com.example.ui.theme.VoiceEmeraldGlowB
import com.example.ui.theme.VoiceMagentaBaseBottom
import com.example.ui.theme.VoiceMagentaBaseTop
import com.example.ui.theme.VoiceMagentaBorder
import com.example.ui.theme.VoiceMagentaGlowA
import com.example.ui.theme.VoiceMagentaGlowB
import com.example.ui.theme.VoiceTealBaseBottom
import com.example.ui.theme.VoiceTealBaseTop
import com.example.ui.theme.VoiceTealBorder
import com.example.ui.theme.VoiceTealGlowA
import com.example.ui.theme.VoiceTealGlowB

enum class GlassTone {
    TEAL, AMBER, MAGENTA, EMERALD
}

private data class GlassPalette(
    val baseTop: Color,
    val baseBottom: Color,
    val glowA: Color,
    val glowB: Color,
    val glowAOffset: Offset,
    val glowBOffset: Offset,
    val border: Color
)

private fun GlassTone.palette(): GlassPalette = when (this) {
    GlassTone.TEAL -> GlassPalette(
        baseTop = VoiceTealBaseTop,
        baseBottom = VoiceTealBaseBottom,
        glowA = VoiceTealGlowA,
        glowB = VoiceTealGlowB,
        glowAOffset = Offset(0.85f, 0.15f),
        glowBOffset = Offset(0.15f, 0.85f),
        border = VoiceTealBorder
    )
    GlassTone.AMBER -> GlassPalette(
        baseTop = VoiceAmberBaseTop,
        baseBottom = VoiceAmberBaseBottom,
        glowA = VoiceAmberGlowA,
        glowB = VoiceAmberGlowB,
        glowAOffset = Offset(0.85f, 0.20f),
        glowBOffset = Offset(0.15f, 0.85f),
        border = VoiceAmberBorder
    )
    GlassTone.MAGENTA -> GlassPalette(
        baseTop = VoiceMagentaBaseTop,
        baseBottom = VoiceMagentaBaseBottom,
        glowA = VoiceMagentaGlowA,
        glowB = VoiceMagentaGlowB,
        glowAOffset = Offset(0.50f, 0.10f),
        glowBOffset = Offset(0.50f, 0.95f),
        border = VoiceMagentaBorder
    )
    GlassTone.EMERALD -> GlassPalette(
        baseTop = VoiceEmeraldBaseTop,
        baseBottom = VoiceEmeraldBaseBottom,
        glowA = VoiceEmeraldGlowA,
        glowB = VoiceEmeraldGlowB,
        glowAOffset = Offset(0.80f, 0.15f),
        glowBOffset = Offset(0.20f, 0.90f),
        border = VoiceEmeraldBorder
    )
}

@Composable
fun GlassAccentCard(
    tone: GlassTone,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = tone.palette()
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else palette.border,
        animationSpec = tween(160),
        label = "glassCardBorder"
    )
    val borderWidth = if (selected) 2.dp else 1.dp

    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(palette.baseTop, palette.baseBottom),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.glowA, Color.Transparent),
                        center = Offset(
                            size.width * palette.glowAOffset.x,
                            size.height * palette.glowAOffset.y
                        ),
                        radius = size.maxDimension * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.glowB, Color.Transparent),
                        center = Offset(
                            size.width * palette.glowBOffset.x,
                            size.height * palette.glowBOffset.y
                        ),
                        radius = size.maxDimension * 0.85f
                    )
                )
                // Inner top rim highlight mirroring CSS inset 0 1px 0 rgba(255,255,255,0.24)
                drawLine(
                    color = GlassHighlightTop,
                    start = Offset(24.dp.toPx(), 1f),
                    end = Offset(size.width - 24.dp.toPx(), 1f),
                    strokeWidth = 1.5f
                )
            }
            .border(width = borderWidth, color = borderColor, shape = shape),
        content = content
    )
}

@Composable
fun GlassSurfaceContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderColor: Color = GlassRowBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f))
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(GlassRowStart, GlassRowMid, GlassRowEnd),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawLine(
                    color = GlassHighlightTop.copy(alpha = 0.16f),
                    start = Offset(20.dp.toPx(), 1f),
                    end = Offset(size.width - 20.dp.toPx(), 1f),
                    strokeWidth = 1f
                )
            }
            .border(BorderStroke(1.dp, borderColor), shape = shape),
        content = content
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))
                .border(1.dp, GlassRowBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ListenPillButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    idleLabel: String = stringResource(R.string.action_listen),
    playingLabel: String = stringResource(R.string.action_playing),
    testTag: String = "listen_pill"
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = GlassListenPillBg,
        border = BorderStroke(1.dp, GlassListenPillBorder),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPlaying) playingLabel else idleLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.inverseSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) playingLabel else idleLabel,
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun LocalAvatarImage(
    resId: Int,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    )
}

@Composable
fun EventoBrandHeader(
    eventSubtitle: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            LocalAvatarImage(
                resId = R.drawable.img_evento_emblem,
                contentDescription = stringResource(R.string.cd_brand_logo),
                size = 38.dp
            )
            Column {
                Text(
                    text = stringResource(R.string.brand_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = eventSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        GlassIconButton(
            icon = Icons.Outlined.Tune,
            contentDescription = stringResource(R.string.cd_open_settings),
            onClick = onOpenSettings,
            testTag = "header_settings_button"
        )
    }
}

@Composable
fun EventoSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        GlassIconButton(
            icon = Icons.Outlined.ChevronLeft,
            contentDescription = stringResource(R.string.cd_go_back),
            onClick = onBack,
            testTag = "topbar_back_button"
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        if (trailingContent != null) {
            Box(
                modifier = Modifier.padding(end = 8.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                trailingContent()
            }
        } else {
            Spacer(modifier = Modifier.width(48.dp))
        }
    }
}

enum class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    CALLS("calls", R.string.nav_calls, Icons.AutoMirrored.Rounded.ListAlt, Icons.AutoMirrored.Outlined.ListAlt),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun EventoFloatingBottomNav(
    currentTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurfaceContainer(
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(160),
                        label = "navPillBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "navPillContent"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(bgColor)
                            .clickable(role = Role.Tab) { onSelectTab(tab) }
                            .testTag("nav_tab_${tab.route}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
